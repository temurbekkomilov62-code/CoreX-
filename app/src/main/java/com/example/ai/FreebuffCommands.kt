package com.example.ai

import java.util.UUID

data class SlashCommandSpec(
    val command: String,
    val title: String,
    val description: String,
    val insertsArg: Boolean = false
)

data class SubagentSkill(
    val handle: String,
    val displayName: String,
    val roleSummary: String,
    val systemDirective: String
)

data class QueuedChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class CustomSkillItem(
    val slug: String,
    val path: String,
    val content: String
)

data class WorkspaceCheckpoint(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
    val files: Map<String, String>
)

data class DiffLine(
    val prefix: Char,
    val text: String
)

data class FileDiffEntry(
    val fileName: String,
    val status: String,
    val lines: List<DiffLine>
)

fun computeWorkspaceDiff(
    baseline: Map<String, String>,
    current: Map<String, String>
): List<FileDiffEntry> {
    val allPaths = (baseline.keys + current.keys).toSortedSet()
    val entries = mutableListOf<FileDiffEntry>()
    for (path in allPaths) {
        val oldText = baseline[path]
        val newText = current[path]
        if (oldText == newText) continue
        when {
            oldText == null && newText != null -> {
                val added = newText.lines().take(60).map { DiffLine('+', it) }
                entries.add(FileDiffEntry(path, "Yangi", added))
            }
            oldText != null && newText == null -> {
                val removed = oldText.lines().take(60).map { DiffLine('-', it) }
                entries.add(FileDiffEntry(path, "O'chirilgan", removed))
            }
            oldText != null && newText != null -> {
                val oldLines = oldText.lines()
                val newLines = newText.lines()
                val diffLines = mutableListOf<DiffLine>()
                val maxLen = maxOf(oldLines.size, newLines.size).coerceAtMost(120)
                for (i in 0 until maxLen) {
                    val o = oldLines.getOrNull(i)
                    val n = newLines.getOrNull(i)
                    if (o == n) {
                        if (o != null && diffLines.size < 80) diffLines.add(DiffLine(' ', o))
                    } else {
                        if (o != null && diffLines.size < 80) diffLines.add(DiffLine('-', o))
                        if (n != null && diffLines.size < 80) diffLines.add(DiffLine('+', n))
                    }
                }
                entries.add(FileDiffEntry(path, "O'zgargan", diffLines))
            }
        }
    }
    return entries
}

data class PendingApprovalAction(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val actionKind: String,
    val payload: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class EcosystemProject(
    val name: String,
    val repo: String,
    val license: String,
    val category: String,
    val summary: String,
    val url: String,
    val isApiProxy: Boolean = false
)

data class WhiteboardNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val x: Float = 40f,
    val y: Float = 40f,
    val colorKey: String = "amber",
    val votes: Int = 0
)

data class RewardQuestSpec(
    val id: String,
    val title: String,
    val description: String,
    val xpReward: Int
)

enum class ExecutionTarget(val label: String, val shortLabel: String) {
    LOCAL_DEVICE("Shu qurilma", "Qurilma"),
    OPENCODE_CLOUD("OpenCode AI", "OpenCode"),
    MULTI_AGENT("Ko'p agentli (Jamoa)", "Jamoa");

    companion object {
        fun fromName(raw: String?): ExecutionTarget =
            entries.firstOrNull { it.name == raw } ?: LOCAL_DEVICE
    }
}

object FreebuffCatalog {
    val slashCommands: List<SlashCommandSpec> = listOf(
        SlashCommandSpec("/buffy", "Buffy", "Yagona uzluksiz shaxsiy AI suhbatini ochish"),
        SlashCommandSpec("/design", "Design Canvas", "Matndan UI/UX kanvas dizayn yaratish va tahrirlash", insertsArg = true),
        SlashCommandSpec("/whiteboard", "Whiteboard", "Interaktiv g'oya doskasi, blok-sxema va ovoz berish"),
        SlashCommandSpec("/rewards", "Rewards & XP", "Kvestlar, XP, streak va ochiladigan mavzular"),
        SlashCommandSpec("/remember", "Xotiraga saqlash", "Faktni doimiy xotiraga tez saqlash", insertsArg = true),
        SlashCommandSpec("/theme", "Mavzuni almashtirish", "Chat orqali rang mavzusini almashtirish", insertsArg = true),
        SlashCommandSpec("/goal", "Maqsad", "Vazifa tugallanish shartini belgilash", insertsArg = true),
        SlashCommandSpec("/plan", "Reja", "Kod yozishdan oldin bosqichma-bosqich reja tuzish", insertsArg = true),
        SlashCommandSpec("/interview", "Intervyu", "Reja va koddan oldin aniqlashtiruvchi savollar so'rash", insertsArg = true),
        SlashCommandSpec("/search", "Code Searcher", "AI chaqirmasdan workspace fayllaridan tezkor qidirish", insertsArg = true),
        SlashCommandSpec("/review", "Tekshiruv", "Kod, diff va xatolarni sinchkov tekshirish", insertsArg = true),
        SlashCommandSpec("/browser", "Jonli Brauzer", "WebView jonli brauzerni ochish (2FA/Login nazorati bilan)"),
        SlashCommandSpec("/build", "Sayt Yasash", "Jonli HTML/CSS/JS preview va shablonlar bilan sayt qurish", insertsArg = true),
        SlashCommandSpec("/shop", "Shop Panel", "Xavfsiz xarid va narx solishtirish yordamchisini ochish", insertsArg = true),
        SlashCommandSpec("/doc", "Hujjat (Doc)", "Tartibli Markdown/HTML hujjat tayyorlash", insertsArg = true),
        SlashCommandSpec("/sheet", "Jadval (Sheet)", "CSV va Markdown jadval yaratish", insertsArg = true),
        SlashCommandSpec("/slide", "Taqdimot (Slide)", "HTML slayd-taqdimot (deck) tayyorlash", insertsArg = true),
        SlashCommandSpec("/hub", "Open-Source Hub", "20 ta ochiq kodli Freebuff muqobillari katalogi"),
        SlashCommandSpec("/compact", "Qisqartirish", "Uzoq suhbat tarixini ixcham xulosaga siqish"),
        SlashCommandSpec("/undo", "Bekor qilish", "Oxirgi savol-javobni orqaga qaytarish"),
        SlashCommandSpec("/redo", "Qayta tiklash", "Bekor qilingan xabarni qaytarish"),
        SlashCommandSpec("/bash", "Terminal (!cmd)", "Chat ichida shell buyrug'ini bajarish", insertsArg = true),
        SlashCommandSpec("/init", "AGENTS.md", "Loyiha qoidalari (AGENTS.md) faylini yaratish"),
        SlashCommandSpec("/skills", "Sub-agentlar", "9 ta maxsus AI ko'nikmasi va SKILL.md"),
        SlashCommandSpec("/diff", "Diff Review", "Oxirgi checkpoint bilan fayl o'zgarishlarini ko'rish"),
        SlashCommandSpec("/checkpoint", "Checkpoint", "Hozirgi workspace holatini tiklash nuqtasi qilib saqlash", insertsArg = true),
        SlashCommandSpec("/workspace", "Workspace", "Fayllar, AGENTS.md va artefaktlar panelini ochish"),
        SlashCommandSpec("/new", "Yangi suhbat", "Toza yangi suhbat boshlash")
    )

    val ecosystemCategories: List<String> = listOf(
        "Hammasi",
        "Freebuff baza",
        "Kodlash agentlari",
        "Yordamchi & Brauzer",
        "Sayt konstruktori"
    )

    val rewardQuests: List<RewardQuestSpec> = listOf(
        RewardQuestSpec("first_chat", "Birinchi muloqot", "CoreX yoki Buffy bilan chat boshlash", 15),
        RewardQuestSpec("use_plan", "Rejalashtiruvchi", "/plan yoki /interview buyrug'ini ishlatish", 20),
        RewardQuestSpec("use_memory", "Shaxsiy xotira", "\"remember ...\" yoki /remember orqali fakt saqlash", 20),
        RewardQuestSpec("use_design", "UI Dizayner", "Design Canvas'da maket yaratish yoki ochish", 25),
        RewardQuestSpec("use_whiteboard", "Whiteboard ustasi", "Doskaga g'oya/stiker qo'shish va saqlash", 25),
        RewardQuestSpec("use_builder", "Veb-quruvchi", "Sayt yasash bo'limida HTML shablon saqlash", 30),
        RewardQuestSpec("use_skill", "Custom Skill", "Workspace ichida SKILL.md yaratish", 30)
    )

    val ecosystemProjects: List<EcosystemProject> = listOf(
        EcosystemProject(
            name = "Freebuff",
            repo = "CodebuffAI/freebuff",
            license = "Apache-2.0",
            category = "Freebuff baza",
            summary = "Rasmiy CLI, 9 ta sub-agent va @codebuff/sdk ochiq kodli repozitoriysi.",
            url = "https://github.com/CodebuffAI/freebuff"
        ),
        EcosystemProject(
            name = "Freebuff2API",
            repo = "Quorinex/Freebuff2API",
            license = "MIT",
            category = "Freebuff baza",
            summary = "Freebuff modellarini OpenAI API formatida ishlatish uchun hamjamiyat proksisi.",
            url = "https://github.com/Quorinex/Freebuff2API",
            isApiProxy = true
        ),
        EcosystemProject(
            name = "OpenCode",
            repo = "sst/opencode",
            license = "MIT",
            category = "Kodlash agentlari",
            summary = "200+ provayder, Ollama/LM Studio va HTTP+SSE mobil boshqaruvli terminal agenti.",
            url = "https://github.com/sst/opencode",
            isApiProxy = true
        ),
        EcosystemProject(
            name = "OpenHands",
            repo = "All-Hands-AI/OpenHands",
            license = "MIT",
            category = "Kodlash agentlari",
            summary = "Docker sandbox ichida kod, terminal va brauzerni boshqaruvchi to'liq platforma.",
            url = "https://github.com/All-Hands-AI/OpenHands"
        ),
        EcosystemProject(
            name = "Cline",
            repo = "cline/cline",
            license = "Apache-2.0",
            category = "Kodlash agentlari",
            summary = "VS Code va MCP vositalari bilan kengaytiriladigan avtonom kodlash agenti.",
            url = "https://github.com/cline/cline"
        ),
        EcosystemProject(
            name = "Goose",
            repo = "block/goose",
            license = "Apache-2.0",
            category = "Kodlash agentlari",
            summary = "Desktop va terminalda ishlaydigan, MCP qo'llab-quvvatlovchi ochiq kodli agent.",
            url = "https://github.com/block/goose"
        ),
        EcosystemProject(
            name = "Kilo Code",
            repo = "Kilo-Org/kilocode",
            license = "MIT",
            category = "Kodlash agentlari",
            summary = "Reja, arxitektor va kodlash rejimlariga ega VS Code ochiq kodli agenti.",
            url = "https://github.com/Kilo-Org/kilocode"
        ),
        EcosystemProject(
            name = "Atomic Agent",
            repo = "atomicagent.io",
            license = "MIT",
            category = "Kodlash agentlari",
            summary = "Lokal modellarni API kalitsiz ishlatuvchi va Telegram/Discord'ga ulanuvchi agent.",
            url = "https://atomicagent.io"
        ),
        EcosystemProject(
            name = "OpenClaw",
            repo = "openclaw/openclaw",
            license = "MIT",
            category = "Yordamchi & Brauzer",
            summary = "Telegram, WhatsApp, Slack va Discord orqali ishlaydigan shaxsiy AI yordamchi.",
            url = "https://github.com/openclaw/openclaw"
        ),
        EcosystemProject(
            name = "Hermes Agent",
            repo = "NousResearch/hermes-agent",
            license = "MIT",
            category = "Yordamchi & Brauzer",
            summary = "O'zi uchun yangi ko'nikmalar (skills) yozib rivojlanadigan Nous Research agenti.",
            url = "https://github.com/NousResearch/hermes-agent"
        ),
        EcosystemProject(
            name = "nod",
            repo = "n8n-io/nod",
            license = "TypeScript",
            category = "Yordamchi & Brauzer",
            summary = "O'z kompyuteri va brauzeriga ega, muhim amaldan oldin tasdiq so'rovchi n8n agenti.",
            url = "https://github.com/n8n-io/nod"
        ),
        EcosystemProject(
            name = "hob-bot",
            repo = "hob-bot/hob-bot",
            license = "TypeScript",
            category = "Yordamchi & Brauzer",
            summary = "Jonli boshqariladigan cloud brauzer va tasdiqlash qoidalariga ega self-hosted agent.",
            url = "https://github.com/hob-bot/hob-bot"
        ),
        EcosystemProject(
            name = "suparagent",
            repo = "Anil-matcha/suparagent",
            license = "Python",
            category = "Yordamchi & Brauzer",
            summary = "300+ plagin va cloud brauzerli Buffy'ga muqobil self-hosted AI yordamchi.",
            url = "https://github.com/Anil-matcha/suparagent"
        ),
        EcosystemProject(
            name = "OpenManus",
            repo = "FoundationAgents/OpenManus",
            license = "MIT",
            category = "Yordamchi & Brauzer",
            summary = "Fayllar, chuqur tadqiqot va Browser Use bilan ishlaydigan Manus muqobili.",
            url = "https://github.com/FoundationAgents/OpenManus"
        ),
        EcosystemProject(
            name = "Nanobrowser",
            repo = "nanobrowser/nanobrowser",
            license = "Apache-2.0",
            category = "Yordamchi & Brauzer",
            summary = "Real brauzerda klik qilish va forma to'ldirish uchun ochiq kodli AI agent.",
            url = "https://github.com/nanobrowser/nanobrowser"
        ),
        EcosystemProject(
            name = "Skyvern",
            repo = "Skyvern-AI/skyvern",
            license = "AGPL-3.0",
            category = "Yordamchi & Brauzer",
            summary = "Ko'rish (vision) asosida veb-saytlarni avtomatlashtiruvchi brauzer agenti.",
            url = "https://github.com/Skyvern-AI/skyvern"
        ),
        EcosystemProject(
            name = "Steel Browser",
            repo = "steel-dev/steel-browser",
            license = "Apache-2.0",
            category = "Yordamchi & Brauzer",
            summary = "AI agentlar uchun ochiq kodli jonli sandbox brauzer infratuzilmasi.",
            url = "https://github.com/steel-dev/steel-browser"
        ),
        EcosystemProject(
            name = "bolt.diy",
            repo = "stackblitz-labs/bolt.diy",
            license = "MIT",
            category = "Sayt konstruktori",
            summary = "Brauzerda full-stack sayt va ilovalarni yaratish va jonli preview vositasi.",
            url = "https://github.com/stackblitz-labs/bolt.diy"
        ),
        EcosystemProject(
            name = "Dyad",
            repo = "dyad-sh/dyad",
            license = "Apache-2.0",
            category = "Sayt konstruktori",
            summary = "O'z kompyuteringizda lokal ishlaydigan ochiq kodli AI ilova konstruktori.",
            url = "https://github.com/dyad-sh/dyad"
        ),
        EcosystemProject(
            name = "Onlook",
            repo = "onlook-dev/onlook",
            license = "Apache-2.0",
            category = "Sayt konstruktori",
            summary = "Vizual dizayn va kodni birlashtiruvchi ochiq kodli React/web muharriri.",
            url = "https://github.com/onlook-dev/onlook"
        )
    )

    /**
     * 9 specialized Freebuff-style subagents / skills available via @handle or /skills.
     */
    val subagents: List<SubagentSkill> = listOf(
        SubagentSkill(
            handle = "file-picker",
            displayName = "File Picker",
            roleSummary = "Kerakli fayllar va tuzilmani tezkor topadi",
            systemDirective = "SUBAGENT REJIMI (@file-picker): Avval workspace fayllari va tuzilmasini aniqlab, qaysi fayllar kerakligini qisqa ro'yxat qilib ko'rsat."
        ),
        SubagentSkill(
            handle = "planner",
            displayName = "Planner",
            roleSummary = "Vazifani aniq qadamlarga bo'lib rejalashtiradi",
            systemDirective = "SUBAGENT REJIMI (@planner): Darhol kod yozishdan oldin aniq arxitektura va bajarish rejasini bosqichma-bosqich tuz."
        ),
        SubagentSkill(
            handle = "editor",
            displayName = "Editor",
            roleSummary = "Aniq, minimal va toza kod o'zgartirishlari kiritadi",
            systemDirective = "SUBAGENT REJIMI (@editor): Mavjud uslubga mos, minimal, ishlaydigan va toza kod yoz."
        ),
        SubagentSkill(
            handle = "reviewer",
            displayName = "Code Reviewer",
            roleSummary = "Xato, xavfsizlik va samaradorlikni tekshiradi",
            systemDirective = "SUBAGENT REJIMI (@reviewer): Buglar, xavfsizlik zaifliklari, chekka holatlar va unumdorlik muammolarini qattiq tekshir va aniq yechim ber."
        ),
        SubagentSkill(
            handle = "thinker",
            displayName = "Deep Thinker",
            roleSummary = "Murakkab muammolarni chuqur tahlil qiladi",
            systemDirective = "SUBAGENT REJIMI (@thinker): Masala yechimlarini chuqur solishtir, trade-off larni ko'rsat va eng maqbul variantni asosla."
        ),
        SubagentSkill(
            handle = "researcher",
            displayName = "Web Researcher",
            roleSummary = "Jonli veb-qidiruv va manbalar asosida javob beradi",
            systemDirective = "SUBAGENT REJIMI (@researcher): Kerak bo'lsa jonli qidiruvdan foydalanib, faktlar va aniq manbalar bilan javob ber."
        ),
        SubagentSkill(
            handle = "browser",
            displayName = "Browser & Screen",
            roleSummary = "Ekran agenti orqali UI/ilova holatini tekshiradi",
            systemDirective = "SUBAGENT REJIMI (@browser): SkyDive ekran agenti imkoniyatlaridan foydalanib ekrandagi interfeysni tahlil qil."
        ),
        SubagentSkill(
            handle = "terminal",
            displayName = "Terminal Ops",
            roleSummary = "Shell buyruqlari va avtomatlashtirish bilan ishlaydi",
            systemDirective = "SUBAGENT REJIMI (@terminal): Kerak bo'lsa run_terminal_command vositasidan foydalanib xavfsiz tekshiruv buyruqlarini bajar."
        ),
        SubagentSkill(
            handle = "media",
            displayName = "Media Builder",
            roleSummary = "Rasm, PDF, HTML va MP4 video tayyorlaydi",
            systemDirective = "SUBAGENT REJIMI (@media): Foydalanuvchi so'roviga mos chiroyli rasm, hujjat yoki video yaratish vositalarini ishlat."
        )
    )

    val defaultAgentsMd: String = """
        # CoreX AGENTS.md (Loyiha qoidalari)

        Ushbu fayl Freebuff uslubidagi loyiha bilimlar bazasi bo'lib, CoreX AI har bir javobda unga amal qiladi.

        ## Asosiy qoidalar
        - Javoblarni qisqa, aniq va ravon o'zbek tilida (lotin yozuvida) ber.
        - Kod yozganda toza arxitektura va xavfsiz amaliyotlarga rioya qil.
        - Keraksiz fayl o'zgartirishlaridan qoch va mavjud funksiyalarni buzma.

        ## Afzalliklar
        - Platforma: Android (Kotlin + Jetpack Compose + Material 3)
        - Tekshiruv: har doim xato va chekka holatlarni hisobga ol.
    """.trimIndent()
}
