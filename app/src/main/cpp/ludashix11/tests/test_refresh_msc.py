#!/usr/bin/env python3
"""A panel refresh change must not reset/re-scale the X11 Present clock."""
import os
import socket
import struct
import subprocess
import sys
import time
from test_wire import Client

def run(binary):
    channel, child = socket.socketpair()
    process = subprocess.Popen([binary, str(child.fileno())], pass_fds=[child.fileno()],
        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True,
        env=dict(os.environ, LUDASHI_HOST_INPUT="1", LUDASHI_HOST_CURSOR_HIDDEN="1"))
    child.close()
    try:
        assert process.stdout.readline().strip() == "ready"
        c = Client(channel)
        win, pixmap = c.base | 1, c.base | 2
        c.send(1, payload=struct.pack("<IIhhHHHHII", win, c.root, 0, 0, 64, 64, 0, 1, 0, 0))
        c.send(8, payload=struct.pack("<I", win))
        c.send(53, 24, struct.pack("<IIHH", pixmap, win, 64, 64))
        present = c.extension("Present")
        c.send(present, 3, struct.pack("<III", c.base | 3, win, 2))
        c.barrier()
        samples = []
        for i, rate in enumerate((60, 120, 120, 60, 90, 90, 60, 60), 1):
            process.stdin.write(f"refresh {rate}\n")
            process.stdin.flush()
            assert process.stdout.readline().strip() == "input"
            time.sleep(.040 if samples and samples[-1][0] == rate else .017)
            c.send(present, 1, struct.pack("<IIIIIhhIIIIIQQQ", win, pixmap, i, *([0] * 12)))
            p = c.packet()
            assert p[0] == 35 and struct.unpack_from("<H", p, 8)[0] == 1
            ust, msc = struct.unpack_from("<QQ", p, 24)
            samples.append((rate, ust, msc))
        c.close()
        for (prev, u1, m1), (rate, u2, m2) in zip(samples, samples[1:]):
            # At the switch, the rate for each subinterval is bounded by
            # the two modes. Allow one cycle for truncation of the endpoints.
            dt = (u2 - u1) / 1e6
            cycles = m2 - m1
            assert dt > 0 and cycles >= 0, samples
            assert min(prev, rate) * dt - 1 <= cycles <= max(prev, rate) * dt + 1, samples
        print("PASS: continuous Present MSC across mode changes", [m[2] for m in samples])
    finally:
        process.terminate()
        process.wait(10)
        channel.close()
        assert process.returncode == 0, process.stderr.read()

if __name__ == "__main__":
    run(sys.argv[1])
