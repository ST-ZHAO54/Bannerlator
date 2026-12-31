package com.winlator.star.ui.files

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.star.core.StringUtils
import com.winlator.star.netdrive.NetDrive
import com.winlator.star.netdrive.NetKind
import com.winlator.star.ui.screens.OutlinedAlertDialog

/** The form's fields as typed (port as text), turned back into a drive by [toDrive]. */
internal class NetForm(d: NetDrive) {
    val id = d.id
    var kind by mutableStateOf(d.kind)
    var name by mutableStateOf(d.name)
    var host by mutableStateOf(d.host)
    var port by mutableStateOf(if (d.port > 0) d.port.toString() else "")
    var folder by mutableStateOf(d.folder)
    var user by mutableStateOf(d.user)
    var password by mutableStateOf(d.password)
    var https by mutableStateOf(d.https)

    val valid: Boolean
        get() = host.isNotBlank() && !host.contains('/') && !host.contains(' ') && (port.isBlank() || port.toIntOrNull()?.let { it in 1..65535 } == true) &&
            (kind != NetKind.SFTP || user.isNotBlank())

    fun toDrive() = NetDrive(
        id = id, kind = kind, name = name.trim(), host = host.trim(), port = port.trim().toIntOrNull() ?: 0,
        user = user.trim(), password = password, folder = folder.trim().trim('/'), https = https && kind == NetKind.WEBDAV,
    )

    /** What the user name field says when left blank. */
    val userHint: String get() = when (kind) {
        NetKind.SMB -> com.winlator.star.ui.simple.T("Blank = guest")
        NetKind.FTP -> com.winlator.star.ui.simple.T("Blank = anonymous")
        NetKind.WEBDAV -> com.winlator.star.ui.simple.T("Blank = none")
        NetKind.SFTP -> com.winlator.star.ui.simple.T("Needed")
    }

    val folderLabel: String get() = if (kind == NetKind.SMB) com.winlator.star.ui.simple.T("Share / folder") else com.winlator.star.ui.simple.T("Folder")
}

/** Classic's add / edit / log-in form for a network drive. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun NetDriveDialog(initial: NetDrive, isNew: Boolean, testing: Boolean, error: String?, onDismiss: () -> Unit, onSave: (NetDrive, Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val f = remember(initial.id) { NetForm(initial) }
    OutlinedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) com.winlator.star.ui.simple.T("Add network drive") else "编辑 ${initial.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth()) {
                    NetKind.values().forEach { k ->
                        FilterChip(selected = f.kind == k, onClick = { f.kind = k }, label = { Text(k.short, fontSize = 12.sp) }, modifier = Modifier.padding(end = 6.dp))
                    }
                }
                NetField(f.name, { f.name = it }, com.winlator.star.ui.simple.T("Name"), placeholder = f.host.ifBlank { com.winlator.star.ui.simple.T("My NAS") })
                NetField(f.host, { f.host = it }, com.winlator.star.ui.simple.T("Address"), placeholder = com.winlator.star.ui.simple.T("192.168.1.20 or nas.local"))
                NetField(f.port, { f.port = it.filter(Char::isDigit).take(5) }, com.winlator.star.ui.simple.T("Port"), placeholder = (if (f.kind == NetKind.WEBDAV && f.https) 443 else f.kind.defaultPort).toString(), number = true)
                NetField(f.folder, { f.folder = it }, f.folderLabel, placeholder = com.winlator.star.ui.simple.T("Blank = the top"))
                NetField(f.user, { f.user = it }, com.winlator.star.ui.simple.T("User name"), placeholder = f.userHint)
                NetField(f.password, { f.password = it }, com.winlator.star.ui.simple.T("Password"), password = true)
                if (f.kind == NetKind.WEBDAV) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text("HTTPS", modifier = Modifier.weight(1f))
                        Switch(checked = f.https, onCheckedChange = { f.https = it })
                    }
                }
                if (testing) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(com.winlator.star.ui.simple.T("Connecting…"), color = cs.onSurfaceVariant, fontSize = 13.sp)
                    }
                } else if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error, color = cs.error, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Row {
                if (error != null && !testing) TextButton(onClick = { onSave(f.toDrive(), true) }, enabled = f.valid) { Text(com.winlator.star.ui.simple.T("Save anyway")) }
                TextButton(onClick = { onSave(f.toDrive(), false) }, enabled = f.valid && !testing) { Text(if (error != null) com.winlator.star.ui.simple.T("Try again") else com.winlator.star.ui.simple.T("Save")) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun NetField(value: String, onChange: (String) -> Unit, label: String, placeholder: String? = null, password: Boolean = false, number: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { p -> { Text(p) } },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = when {
            password -> KeyboardOptions(keyboardType = KeyboardType.Password)
            number -> KeyboardOptions(keyboardType = KeyboardType.Number)
            else -> KeyboardOptions.Default
        },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
}

/** Properties of a file or folder on a network drive. */
@Composable
internal fun NetPropertiesDialog(item: FmItem.Net, onDismiss: () -> Unit) {
    OutlinedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((k, v) in netProps(item)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(k, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.width(90.dp))
                        Text(v, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    )
}

/** The lines both looks show for a network item. */
internal fun netProps(item: FmItem.Net): List<Pair<String, String>> = buildList {
    val d = item.drive
    add(com.winlator.star.ui.simple.T("Drive") to d.name)
    add(com.winlator.star.ui.simple.T("Server") to "${d.kind.short} · ${d.host}" + (if (d.port > 0) ":${d.port}" else ""))
    add(com.winlator.star.ui.simple.T("Path") to listOf(d.folder.trim('/'), item.path).filter { it.isNotEmpty() }.joinToString("/"))
    add(com.winlator.star.ui.simple.T("Type") to if (item.isDir) com.winlator.star.ui.simple.T("Folder") else item.name.substringAfterLast('.', "").uppercase().ifBlank { com.winlator.star.ui.simple.T("File") })
    if (!item.isDir) add(com.winlator.star.ui.simple.T("Size") to StringUtils.formatBytes(item.size))
    add(com.winlator.star.ui.simple.T("Modified") to fmDateTime(item.modified))
}

/** The size line of the Add to Games dialog. */
internal fun addSizeText(size: Long?): String = when {
    size == null -> com.winlator.star.ui.simple.T("Measuring…")
    size < 0 -> com.winlator.star.ui.simple.T("Size unknown")
    else -> StringUtils.formatBytes(size)
}

/** Classic's Add to Games: which folder is the game, where it is copied to, which container gets it. */
@Composable
internal fun NetAddGameDialog(net: FmNetOps, req: FmNetOps.AddReq, containers: List<com.winlator.star.container.Container>, chooseFolder: (String, (java.io.File) -> Unit) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val targets = remember { net.addTargets() }
    @Composable
    fun Choice(selected: Boolean, text: String, sub: String? = null, onClick: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp)) {
            RadioButton(selected = selected, onClick = onClick)
            Column(Modifier.weight(1f)) {
                Text(text, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    @Composable
    fun Heading(text: String) = Text(text, color = cs.primary, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
    OutlinedAlertDialog(
        onDismissRequest = { net.addReq = null },
        title = { Text(com.winlator.star.ui.simple.T("Add to Games")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Where the game goes comes first (it was below the folder levels, off screen: user 11-15).
                Heading(com.winlator.star.ui.simple.T("How"))
                Choice(!req.stream, com.winlator.star.ui.simple.T("Copy to this device"), com.winlator.star.ui.simple.T("Plays without the network")) { req.stream = false }
                Choice(req.stream, com.winlator.star.ui.simple.T("Stream from the network (test)"), com.winlator.star.ui.simple.T("Nothing copied first: parts are fetched as the game reads them; the drive must stay on")) { req.stream = true }
                if (!req.stream) {
                    Heading(com.winlator.star.ui.simple.T("Copy to"))
                    targets.forEach { (label, dir) ->
                        Choice(req.target == dir, "$label · Winlator/Games", com.winlator.star.ui.simple.T("%1\$s free", StringUtils.formatBytes(net.freeSpace(dir)))) { req.target = dir }
                    }
                    val custom = req.target?.takeIf { t -> targets.none { it.second == t } }
                    if (custom != null) Choice(true, custom.name.ifBlank { custom.absolutePath }, com.winlator.star.ui.simple.T("%1\$s · %2\$s free", custom.absolutePath, StringUtils.formatBytes(net.freeSpace(custom)))) { }
                    TextButton(onClick = { chooseFolder(com.winlator.star.ui.simple.T("Copy the game to")) { req.target = it } }) { Text(com.winlator.star.ui.simple.T("Choose a folder…")) }
                } else {
                    Heading(com.winlator.star.ui.simple.T("Keep on this device"))
                    com.winlator.star.netdrive.NetStream.Mode.values().forEach { m ->
                        Choice(req.streamMode == m, m.label, streamModeHint(m)) { req.streamMode = m }
                    }
                    Text(com.winlator.star.ui.simple.T("Kept in app storage (internal): %1\$s free", StringUtils.formatBytes(net.appFree())), color = cs.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Heading(com.winlator.star.ui.simple.T("Game folder"))
                Choice(true, req.name, addSizeText(req.size) + if (req.levels.size > 1) (if (req.levelsOpen) com.winlator.star.ui.simple.T(" · tap to close") else com.winlator.star.ui.simple.T(" · tap to change")) else "") {
                    if (req.levels.size > 1) req.levelsOpen = !req.levelsOpen
                }
                if (req.levelsOpen) {
                    req.levels.forEach { lv ->
                        Choice(req.level == lv, com.winlator.star.netdrive.NetFs.nameOf(lv).ifEmpty { req.drive.name }, lv.ifEmpty { req.drive.name }) {
                            if (req.level != lv) { req.level = lv; req.measure() }
                            req.levelsOpen = false
                        }
                    }
                }
                // Which exe Games starts: the best one is picked (the game over a launcher); the user can change it.
                Heading(com.winlator.star.ui.simple.T("Game program"))
                val exes = req.exes
                val pick = req.exePick
                when {
                    exes == null -> Text(com.winlator.star.ui.simple.T("Looking for the game's program…"), color = cs.onSurfaceVariant, fontSize = 12.sp)
                    exes.isEmpty() || pick == null -> Text(com.winlator.star.ui.simple.T("No .exe found in this folder"), color = cs.error, fontSize = 12.sp)
                    else -> {
                        val sz = exes.firstOrNull { it.first == pick }?.second ?: 0L
                        Choice(true, pick.substringAfterLast('/'), "$pick · ${StringUtils.formatBytes(sz)}" + if (exes.size > 1) (if (req.exesOpen) com.winlator.star.ui.simple.T(" · tap to close") else com.winlator.star.ui.simple.T(" · tap to change")) else "") {
                            if (exes.size > 1) req.exesOpen = !req.exesOpen
                        }
                        if (req.exesOpen) exes.forEach { (rel, size) ->
                            Choice(rel == pick, rel.substringAfterLast('/'), "$rel · ${StringUtils.formatBytes(size)}") {
                                req.exePick = rel
                                req.exesOpen = false
                            }
                        }
                    }
                }
                if (containers.size > 1) {
                    Heading(com.winlator.star.ui.simple.T("Container"))
                    containers.forEach { c -> Choice(req.container == c, c.name) { req.container = c } }
                }
                val t = req.target
                val sz = req.size
                if (t != null && !req.stream) {
                    Text("${t.absolutePath}/${req.name}", color = cs.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    if (sz != null && sz > 0 && sz > net.freeSpace(t)) Text(com.winlator.star.ui.simple.T("Not enough free space there"), color = cs.error, fontSize = 13.sp)
                }
                if (containers.isEmpty()) Text(com.winlator.star.ui.simple.T("No container yet: create one first"), color = cs.error, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = { net.confirmAdd(req) }, enabled = (req.stream || req.target != null) && req.container != null) { Text(if (req.stream) com.winlator.star.ui.simple.T("Add") else com.winlator.star.ui.simple.T("Copy and add")) } },
        dismissButton = { TextButton(onClick = { net.addReq = null }) { Text("取消") } },
    )
}

/** The second line of a "Keep on this device" choice. */
internal fun streamModeHint(m: com.winlator.star.netdrive.NetStream.Mode): String = when (m) {
    com.winlator.star.netdrive.NetStream.Mode.KEEP -> com.winlator.star.ui.simple.T("What it loads stays, up to the size limit")
    com.winlator.star.netdrive.NetStream.Mode.STREAM -> com.winlator.star.ui.simple.T("Emptied when the game closes")
    com.winlator.star.netdrive.NetStream.Mode.FULL -> com.winlator.star.ui.simple.T("Fetch all of it now and keep it")
}

/** Classic's "Streamed games": space used and the limit, how each game is kept, empty / remove, free up space. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun NetStreamsDialog(net: FmNetOps) {
    val cs = MaterialTheme.colorScheme
    val hub = com.winlator.star.netdrive.NetHub
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val limit = com.winlator.star.netdrive.NetStream.limit(ctx)
    @Composable
    fun Choice(selected: Boolean, text: String, sub: String? = null, onClick: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp)) {
            RadioButton(selected = selected, onClick = onClick)
            Column(Modifier.weight(1f)) {
                Text(text, fontSize = 14.sp)
                if (sub != null) Text(sub, color = cs.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
    OutlinedAlertDialog(
        onDismissRequest = { net.streamsOpen = false },
        title = { Text(com.winlator.star.ui.simple.T("Streamed games")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(com.winlator.star.ui.simple.T("%1\$s used of %2\$s", StringUtils.formatBytes(hub.streamsTotal), net.limitLabel(limit)), fontSize = 14.sp)
                Text(com.winlator.star.ui.simple.T("Size limit"), color = cs.primary, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    net.limitChoices.forEach { b ->
                        FilterChip(selected = limit == b, onClick = { net.setLimit(b) }, label = { Text(if (b <= 0) com.winlator.star.ui.simple.T("None") else "${b shr 30} GB", fontSize = 11.sp) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Text(com.winlator.star.ui.simple.T("Over the limit, the games played longest ago are emptied first."), color = cs.onSurfaceVariant, fontSize = 12.sp)
                hub.streams.forEach { info ->
                    val g = info.game
                    Text("${g.name} · ${StringUtils.formatBytes(info.bytes)}", color = cs.primary, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
                    com.winlator.star.netdrive.NetStream.Mode.values().forEach { m -> Choice(g.mode == m, m.label) { net.setStreamMode(g, m) } }
                    Row {
                        TextButton(onClick = { net.emptyStream(g) }) { Text(com.winlator.star.ui.simple.T("Empty now")) }
                        TextButton(onClick = { net.removeStreamReq = g }) { Text("移除", color = cs.error) }
                    }
                }
                if (hub.streams.isEmpty()) Text(com.winlator.star.ui.simple.T("No streamed games yet."), color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { net.freeUpStreams() }) { Text(com.winlator.star.ui.simple.T("Free up space")) } },
        dismissButton = { TextButton(onClick = { net.streamsOpen = false }) { Text("关闭") } },
    )
}

/** Classic's network dialogs (form, remove, new folder, rename, delete, add to Games), drawn from [FmNetOps]'s state. */
@Composable
internal fun FmNetDialogs(net: FmNetOps, containers: List<com.winlator.star.container.Container>, chooseFolder: (String, (java.io.File) -> Unit) -> Unit, clearSelections: () -> Unit) {
    net.addReq?.let { NetAddGameDialog(net, it, containers, chooseFolder) }
    if (net.streamsOpen) NetStreamsDialog(net)
    net.removeStreamReq?.let { g ->
        OutlinedAlertDialog(
            onDismissRequest = { net.removeStreamReq = null },
            title = { Text(com.winlator.star.ui.simple.T("Remove \"%1\$s\"?", g.name)) },
            text = { Text(com.winlator.star.ui.simple.T("Removes it from Games and deletes what it keeps on this device. Nothing on the network drive is touched."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { net.removeStream(g) }) { Text("移除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { net.removeStreamReq = null }) { Text("取消") } },
        )
    }
    net.editReq?.let { d ->
        NetDriveDialog(d, net.editIsNew, net.testing, net.testError, onDismiss = { net.editReq = null; net.testError = null }) { drive, anyway -> net.submit(drive, anyway) }
    }
    net.removeReq?.let { d ->
        OutlinedAlertDialog(
            onDismissRequest = { net.removeReq = null },
            title = { Text(com.winlator.star.ui.simple.T("Remove \"%1\$s\"?", d.name)) },
            text = { Text(com.winlator.star.ui.simple.T("Only the saved drive is removed; nothing on it is deleted."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { net.remove(d) }) { Text("移除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { net.removeReq = null }) { Text("取消") } },
        )
    }
    net.newFolderIn?.let { loc -> NameDialog(com.winlator.star.ui.simple.T("New folder"), "", com.winlator.star.ui.simple.T("Create"), { net.newFolderIn = null }) { net.newFolderIn = null; net.createFolder(loc, it) } }
    net.renameTarget?.let { it0 -> NameDialog(com.winlator.star.ui.simple.T("Rename"), it0.name, com.winlator.star.ui.simple.T("Rename"), { net.renameTarget = null }) { net.renameTarget = null; net.rename(it0, it) } }
    if (net.deleteTargets.isNotEmpty()) {
        val victims = net.deleteTargets
        DeleteDialog(victims.map { it.name }, { net.deleteTargets = emptyList() }) {
            net.deleteTargets = emptyList()
            clearSelections()
            net.delete(victims)
        }
    }
}
