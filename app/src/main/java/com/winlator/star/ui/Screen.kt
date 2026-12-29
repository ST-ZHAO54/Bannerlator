package com.winlator.star.ui

sealed class Screen(val route: String, val label: String, val iconName: String) {
    object Containers    : Screen("containers",     "容器",                   "folder")
    object Games         : Screen("games",           "游戏",                   "shortcut")
    object Contents      : Screen("contents",       "组件内容",               "inventory_2")
    object InputControls : Screen("input_controls", "手柄控制",               "sports_esports")
    object AdrenoTools   : Screen("adreno_tools",   "Adrenotools GPU 驱动",   "memory")
    object Wrappers      : Screen("wrapper_manager","管理包装器",             "layers")
    object Saves         : Screen("saves",          "存档",                   "save")
    object SaveManager   : Screen("save_manager",   "存档管理",               "save")
    object FileManager   : Screen("file_manager",   "文件管理",               "folder_open")
    object Settings      : Screen("settings",       "设置",                   "settings")
    object Appearance    : Screen("appearance",     "外观",                   "palette")

    object Gog    : Screen("gog",    "GOG",          "storefront")
    object Epic   : Screen("epic",   "Epic Games",   "storefront")
    object Amazon : Screen("amazon", "Amazon Games", "storefront")
    object Xbox   : Screen("xbox",   "Xbox",         "storefront")
    object Steam  : Screen("steam",  "Steam",        "storefront")
    // Valve's own Steam interface (steamclient/SteamClientActivity), not the Steam store screen.
    object SteamClient : Screen("steam_client", "Steam 客户端", "storefront")

    object ContainerDetail : Screen("container_detail?id={id}", "容器详情", "")

    // Couch/TV launcher shown at startup instead of the normal UI when enable_big_picture_mode is on.
    // Registered as a route (see AppNavGraph) but intentionally NOT listed in the drawer.
    object BigPicture : Screen("big_picture", "大屏模式", "sports_esports")

    companion object {
        val drawerItems by lazy {
            // Screen.Wrappers stays registered as a route (the wrapper manager is now reached via the
            // ☁ cloud button in container/game settings) but is intentionally NOT listed in the drawer.
            listOf(Games, Containers, FileManager, Settings, Appearance, InputControls, Contents, Saves)
        }
        val storeItems by lazy {
            listOf(Gog, Epic, Amazon, Xbox, Steam, SteamClient)
        }
    }
}
