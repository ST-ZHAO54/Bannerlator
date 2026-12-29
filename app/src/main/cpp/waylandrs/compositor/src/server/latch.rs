//! Shared game-layer timeline selection and zero-copy commit pacing.
//!
//! A game at or below the refresh rate: every frame goes up at commit. A game that makes several frames
//! per refresh (vsync off): only the newest one goes up, just before SurfaceFlinger's deadline, and the
//! ones it replaced go back at once. Sending all of them kept each buffer in SurfaceFlinger for more than
//! a refresh, so the game ran out of buffers and its frame rate was capped (Balatro 360 fps instead of 900).

use super::surface::Sid;
use crate::host::{Timeline, Vsync};

/// The newest frame is sent this long before the deadline (the reactor's timers fire up to 1 ms late).
const LEAD_NS: i64 = 2_000_000;
/// Refreshes in a row with two or more frames before the newest-frame mode starts.
const ENTER: u8 = 3;

#[derive(Default)]
pub struct Latch {
    sid: Option<Sid>,
    /// Frames of `sid` since the last vsync.
    commits: u32,
    busy: u8,
    fast: bool,
    /// The deadline of this refresh came with nothing new to send: the next frame goes up at commit.
    open: bool,
    prev: Vsync,
    cur: Vsync,
    pub said: bool,
    sent_tick: i64,
    last_expected: i64,
    period_ns: i64,
    // Extra time reserved after sustained measured misses, separately for copy and direct.
    margin_ns: [i64; 2],
    // Consecutive measured misses per path: an isolated single-frame hiccup does not push margin.
    miss_streak: [u8; 2],
}

impl Latch {
    /// More frames than refreshes: only the newest of a refresh goes up.
    pub fn fast(&self) -> bool {
        self.fast
    }

    /// Adaptive deadline guard margins: `[copy, direct]`, in ns.
    pub fn margins_ns(&self) -> [i64; 2] {
        self.margin_ns
    }

    /// A refresh begins. Some(t) = send the newest frame at `t` (CLOCK_MONOTONIC). Without frame timelines
    /// (below Android 13) there is no deadline to aim at: None, and the refresh's scene sends it.
    pub fn on_vsync(&mut self, v: Vsync, refresh_ns: i64, now: i64) -> Option<i64> {
        self.period_ns = refresh_ns;
        self.prev = std::mem::replace(&mut self.cur, v);
        let n = std::mem::take(&mut self.commits);
        self.busy = if n >= 2 { self.busy.saturating_add(1) } else { 0 };
        self.fast = self.busy >= ENTER;
        self.open = false;
        if !self.fast || v.deadline_ns <= 0 || refresh_ns <= 0 {
            return None;
        }
        let p = if (v.interval_ns - refresh_ns).abs() < refresh_ns / 5 { v.interval_ns } else { refresh_ns };
        // The first deadline still ahead: the timeline of a tick is often two refreshes away.
        let first = v.deadline_ns - LEAD_NS;
        Some(first + (now - first).div_euclid(p) * p + p)
    }

    /// Count arrivals before Mailbox coalesces them.
    pub fn arrived(&mut self, sid: Sid) {
        if self.sid != Some(sid) {
            self.sid = Some(sid);
            self.commits = 0;
            self.busy = 0;
            self.fast = false;
            self.open = false;
        }
        self.commits += 1;
    }

    pub fn may_send(&mut self) -> bool {
        !self.fast || std::mem::take(&mut self.open)
    }

    #[cfg(test)]
    fn on_commit(&mut self, sid: Sid) -> bool {
        self.arrived(sid);
        self.may_send()
    }

    /// The deadline came and there was nothing new.
    pub fn nothing_new(&mut self) {
        self.open = self.fast;
    }

    /// A target is consumed only by a successful game-layer transaction. Adjacent
    /// callbacks can describe the same display slot with different timeline IDs.
    fn target(&self, ready_ns: i64) -> Option<Timeline> {
        let v = self.cur;
        if v.frame_time_ns == 0 || ready_ns - v.frame_time_ns > 100_000_000 {
            return Some(Timeline::default()); // startup or fallback timer without ticks
        }
        if v.frame_time_ns == self.sent_tick {
            return None;
        }
        if v.vsync_id <= 0 || v.deadline_ns <= 0 || v.expected_present_ns <= 0 {
            return Some(Timeline::default());
        }
        let slot = |t: Vsync| Timeline { id: t.vsync_id, expected_ns: t.expected_present_ns, deadline_ns: t.deadline_ns };
        [slot(self.prev), slot(v), v.next].into_iter().find(|t| {
            t.id > 0 && t.deadline_ns > ready_ns && t.expected_ns - self.last_expected > self.period_ns / 2
        })
    }

    pub fn game_target(&self, now: i64, direct: bool) -> Option<Timeline> {
        let lead = if direct { 0 } else { LEAD_NS };
        self.target(now + lead + self.margin_ns[direct as usize])
    }

    pub fn feedback(&mut self, direct: bool, expected: i64, actual: i64, period: i64) {
        if expected <= 0 || period <= 0 || !crate::cfg::switches().frame_timeline {
            return;
        }
        // Require two consecutive misses before growing the guard so a single isolated hiccup
        // does not push subsequent zero-copy frames into a later refresh. Decay promptly on time;
        // never sleep or push the guard beyond a quarter refresh.
        let i = direct as usize;
        let margin = &mut self.margin_ns[i];
        if actual - expected > period / 2 {
            self.miss_streak[i] = self.miss_streak[i].saturating_add(1);
            if self.miss_streak[i] >= 2 {
                *margin = (*margin + period / 16).min(period / 4);
            }
        } else {
            self.miss_streak[i] = 0;
            *margin = (*margin - period / 64).max(0);
        }
    }

    pub fn submitted(&mut self, target: Timeline) {
        self.sent_tick = self.cur.frame_time_ns;
        self.last_expected = target.expected_ns;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const P: i64 = 8_333_333;

    /// The Odin 3's timelines: a tick's deadline is 13.6 ms ahead.
    fn tick(n: i64) -> Vsync {
        Vsync { frame_time_ns: n * P, vsync_id: 100 + n, expected_present_ns: n * P + 24_600_000, deadline_ns: n * P + 13_600_000, interval_ns: P, source_own: true, ..Default::default() }
    }

    /// `per_refresh` frames per refresh for `n` refreshes; returns the last on_vsync's answer.
    fn run(l: &mut Latch, from: i64, n: i64, per_refresh: u32) -> Option<i64> {
        let mut r = None;
        for i in from..from + n {
            for _ in 0..per_refresh {
                l.on_commit(7);
            }
            r = l.on_vsync(tick(i), P, i * P + 50_000);
        }
        r
    }

    #[test]
    fn game_layer_shares_one_slot_and_skips_expired_deadlines() {
        let mut l = Latch::default();
        let mut v = tick(1);
        v.next = Timeline { id: 502, expected_ns: tick(2).expected_present_ns, deadline_ns: tick(2).deadline_ns };
        l.on_vsync(v, P, P);
        let t = l.target(v.deadline_ns).unwrap();
        assert_eq!(t.id, 502);
        assert_eq!(l.target(v.deadline_ns).unwrap().id, 502); // failed submission can retry
        l.submitted(t);
        assert!(l.target(P).is_none());
        let jittered = Vsync { expected_present_ns: t.expected_ns + 80_000, ..tick(2) };
        l.on_vsync(jittered, P, 2 * P);
        assert!(l.target(2 * P).is_none()); // same slot, different id
        l.on_vsync(tick(3), P, 3 * P);
        assert_eq!(l.target(3 * P).unwrap().id, 103);
    }

    #[test]
    fn no_timeline_still_limits_submissions_until_the_next_tick() {
        let mut l = Latch::default();
        l.on_vsync(Vsync { frame_time_ns: P, ..Default::default() }, P, P);
        l.submitted(l.game_target(P, true).unwrap());
        assert!(l.game_target(P + 1, false).is_none());
        l.on_vsync(Vsync { frame_time_ns: 2 * P, ..Default::default() }, P, 2 * P);
        assert!(l.game_target(2 * P, false).is_some());
        assert!(l.game_target(2 * P + 101_000_000, true).is_some());
    }

    #[test]
    fn measured_misses_only_adjust_the_affected_path() {
        let mut l = Latch::default();
        // A single isolated miss does not raise the guard.
        l.feedback(false, 3 * P, 4 * P, P);
        assert_eq!(l.margin_ns, [0, 0]);
        // Two consecutive misses engage the guard only on that path.
        l.feedback(false, 3 * P, 4 * P, P);
        assert_eq!(l.margin_ns, [P / 16, 0]);
        for _ in 0..40 { l.feedback(false, 3 * P, 4 * P, P); }
        assert_eq!(l.margin_ns[0], P / 4);
        assert_eq!(l.margin_ns[1], 0);
        for _ in 0..40 { l.feedback(false, 3 * P, 3 * P, P); }
        assert_eq!(l.margin_ns[0], 0);
    }

    #[test]
    fn one_frame_per_refresh_goes_up_at_commit() {
        let mut l = Latch::default();
        assert_eq!(run(&mut l, 1, 20, 1), None);
        assert!(!l.fast() && l.on_commit(7));
        // Now and then two in one refresh (130 fps on 120 Hz) is still not a fast game.
        for i in 0..10 {
            run(&mut l, 21 + i * 3, 2, 1);
            run(&mut l, 23 + i * 3, 1, 2);
            assert!(!l.fast());
        }
    }

    #[test]
    fn a_fast_game_sends_its_newest_frame_before_the_next_deadline() {
        let mut l = Latch::default();
        assert_eq!(run(&mut l, 1, 2, 3), None);
        let at = run(&mut l, 3, 1, 3).expect("fast after three busy refreshes");
        assert!(l.fast() && !l.on_commit(7), "frames wait for the deadline");
        // SurfaceFlinger's next deadline belongs to the previous tick's timeline (3 P - P + 13.6 ms).
        assert_eq!(at, 2 * P + 13_600_000 - LEAD_NS);
        assert_eq!(l.target(at).unwrap_or_default().id, 102);
        // Past that deadline the current tick's timeline is the next one.
        assert_eq!(l.target(2 * P + 13_600_000).unwrap_or_default().id, 103);
        assert_eq!(l.target(3 * P + 13_600_000).unwrap_or_default().id, 0);
    }

    #[test]
    fn a_late_frame_goes_up_at_commit_once() {
        let mut l = Latch::default();
        run(&mut l, 1, 4, 2);
        l.nothing_new();
        assert!(l.on_commit(7), "the deadline passed with nothing to send");
        assert!(!l.on_commit(7));
        run(&mut l, 5, 1, 1); // 3 frames this refresh: still fast, a new deadline
        assert!(l.fast() && !l.on_commit(7));
    }

    #[test]
    fn slowing_down_or_another_game_ends_it() {
        let mut l = Latch::default();
        run(&mut l, 1, 5, 4);
        assert!(l.fast());
        run(&mut l, 6, 1, 1);
        assert!(!l.fast() && l.on_commit(7));
        run(&mut l, 7, 5, 4);
        assert!(l.fast() && l.on_commit(8), "a new surface starts at commit");
        assert!(!l.fast());
    }

    #[test]
    fn no_timelines_leaves_it_to_the_scene() {
        let mut l = Latch::default();
        for i in 1..6 {
            l.on_commit(7);
            l.on_commit(7);
            assert_eq!(l.on_vsync(Vsync { frame_time_ns: i * P, interval_ns: P, ..Default::default() }, P, i * P), None);
        }
        assert!(l.fast() && !l.on_commit(7));
        assert_eq!(l.target(0).unwrap_or_default().id, 0);
    }

    #[test]
    fn the_send_time_is_always_ahead_and_within_a_refresh() {
        for lead in [1_000_000, 5_000_000, 9_000_000, 13_600_000, 22_000_000] {
            let mut l = Latch::default();
            for i in 1..8 {
                l.on_commit(7);
                l.on_commit(7);
                let now = i * P + 70_000;
                if let Some(at) = l.on_vsync(Vsync { deadline_ns: i * P + lead, ..tick(i) }, P, now) {
                    assert!(at > now && at <= now + P, "lead {lead}: {at} vs {now}");
                }
            }
        }
    }
}
