package com.slopus.happy.agent

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/** One row of an agent connection's home. [key] is stable for the row's whole life. */
@Immutable
sealed interface AgentFeedRow {
    val key: String

    /** Where a section starts: its rows are one card. It has no title, as on iOS; a pin group's [id] tells its cards apart. */
    data class Section(val section: AgentFeedSection, val id: String? = null) : AgentFeedRow {
        override val key get() = "section-${section.key}" + (id?.let { "-$it" } ?: "")
    }

    /**
     * A pin group's title over its card (happy-cluster docs/pinned-tasks.md):
     * its icon, name and a chevron; its tasks follow unless [collapsed].
     */
    data class PinGroupHeader(val id: String, val name: String, val icon: PinIcon?, val collapsed: Boolean, val count: Int) : AgentFeedRow {
        override val key get() = "pin-group-$id"
    }

    /** "Recent" over the tasks in no pin group, where the server has pins. */
    data object RecentHeading : AgentFeedRow {
        override val key get() = "recent-heading"
    }

    /** Desktop's fixed Artifacts row, under Activity: the agent's artifacts, newest first. */
    data object Artifacts : AgentFeedRow {
        override val key get() = "artifacts"
    }

    /** Desktop's Plugins row under Artifacts, where the connection has plugins: those installed and the rest it offers. */
    data object Plugins : AgentFeedRow {
        override val key get() = "plugins"
    }

    /** Desktop's Pipelines row under Plugins, where the server runs pipelines: them and every run. */
    data object Pipelines : AgentFeedRow {
        override val key get() = "pipelines"
    }

    /** Desktop's Feed row (Activity), first on home, while the computer keeps a feed for the person: how many entries they haven't seen. */
    data class Feed(val unread: Int) : AgentFeedRow {
        override val key get() = "feed"
    }
    /**
     * A Surface: a system monitor, a vault or a chat ([type]), as search
     * finds it; home lists none. It opens on its own page. A [locked] vault
     * is listed for the team, but the person's role can't open it.
     */
    data class Surface(val id: String, val name: String, val type: String, val locked: Boolean = false) : AgentFeedRow {
        override val key get() = "surface-$id"
    }

    /**
     * A project, or one of its worktrees at [depth] 1: its conversations
     * follow, a level in. It opens nothing. A project wears a [mark]; a
     * worktree none. [running]: work runs in one of the conversations under
     * it and none waits on a question (desktop's project and workspace
     * `activity`).
     */
    data class Folder(
        val id: String,
        val name: String,
        val depth: Int,
        val mark: FolderMark? = null,
        val running: Boolean = false,
        val lineChanges: WorkspaceLineChanges? = null,
        /** A project whose folder can hold workspaces (`worktreeSupport: "supported"`, API.md "Projects"): new ones are made under it. */
        val workspaces: Boolean = false,
        /**
         * What archiving this row archives on the computer: a worktree's
         * workspace, with its chats; null for a project, which the agent
         * archives only as a whole project.
         */
        val archive: ArchiveTarget? = null,
    ) : AgentFeedRow {
        override val key get() = "folder-$id"
    }

    /**
     * A channel the person is in, under Channels: "# name", a lock for a
     * [private] one. Unread, its name is bold with [unread] beside it,
     * [mentions] of the person standing out; [marked] alone (marked unread,
     * no count) is a dot.
     */
    data class Channel(
        val channelId: String,
        val name: String,
        val private: Boolean = false,
        val unread: Int = 0,
        val mentions: Int = 0,
        val marked: Boolean = false,
        val notify: com.slopus.happy.messaging.NotifyLevel = com.slopus.happy.messaging.NotifyLevel.Mentions,
    ) : AgentFeedRow {
        override val key get() = "channel-$channelId"
    }

    /** A direct message, under Direct messages: the [people] in it but the reader, by name and face; unread as a channel is. */
    data class DirectMessage(
        val channelId: String,
        val people: List<TeamUser>,
        val unread: Int = 0,
        val mentions: Int = 0,
        val marked: Boolean = false,
        val notify: com.slopus.happy.messaging.NotifyLevel = com.slopus.happy.messaging.NotifyLevel.All,
    ) : AgentFeedRow {
        override val key get() = "dm-$channelId"
    }

    /** The foot of Channels (add: create or browse) or of Direct messages (a new one). */
    data class MessagingAdd(val section: AgentFeedSection) : AgentFeedRow {
        override val key get() = "add-${section.key}"
    }

    /**
     * Home's New project, the projects card's last row where the person may
     * add a project. Never derived with the feed: home's list puts it there
     * ([com.slopus.happy.ui.connection.agentHomeItems]).
     */
    data object NewProject : AgentFeedRow {
        override val key get() = "new-project"
    }

    /** One conversation; its subtasks follow it, a level in. */
    data class Conversation(
        val agentId: String,
        /** The bot's or task's name, the agent's title, or null before it has one. */
        val title: String?,
        val kind: ConversationKind,
        val depth: Int,
        /** A bot's picture as the agent serves it (`/v0/bots/:id/avatar`) and its ThumbHash; null where it has none. */
        val picture: String? = null,
        val thumbhash: String? = null,
        /** What a bot or task wears without a picture: the placeholder its own ID picks (happy-ios's `.placeholder(seed:)`). */
        val seed: String? = null,
        /** The person's Happy (the `chief_of_staff` bot): Happy's mark, as on happy-ios. */
        val happy: Boolean = false,
        val working: Boolean = false,
        val unread: Boolean = false,
        /** A question waits for the person. */
        val blocked: Boolean = false,
        val activityAt: Long = 0,
        /** The conversation this subtask is under; null for any other. */
        val parentId: String? = null,
        /** Its turn sits in a scheduled wait. */
        val waiting: Boolean = false,
        /** One of its subtasks listed under it is [running]. */
        val delegating: Boolean = false,
        val workspaceId: String? = null,
        val lineChanges: WorkspaceLineChanges? = null,
        /** A task's own row: the task's ID, which pins it. */
        val taskId: String? = null,
        /** The pin group it is in; null in Recent. */
        val pinGroupId: String? = null,
        /** A draft task (`draft: true`): the person's alone, its agent unstarted, until its first message. */
        val draft: Boolean = false,
        /** What archiving this row archives on the computer; null where the person may not archive it from home. */
        val archive: ArchiveTarget? = null,
    ) : AgentFeedRow {
        override val key get() = "agent-$agentId"

        /**
         * This row as its line draws it (iOS 2932427fe): what only orders or
         * nests it ([activityAt], [parentId]) or only opens it elsewhere
         * ([workspaceId]) left out, so a working agent's activity ticking
         * redraws nothing.
         */
        fun drawn(): Conversation = if (activityAt == 0L && parentId == null && workspaceId == null) this else copy(activityAt = 0, parentId = null, workspaceId = null)

        /**
         * Desktop's `activity == "running"` (summaryActivity): a question
         * waiting on the person outranks everything; then work handed to a
         * subtask counts as this conversation's; then its own turn runs,
         * outside a scheduled wait. A running conversation's title shimmers.
         */
        val running: Boolean get() = !blocked && (delegating || (working && !waiting))
    }

    /**
     * A project's or worktree's chat in the archive ([AgentFeed.archived]):
     * its title, or null before it had one, and where it was, as desktop's
     * `groupMeta` says it ([place]: the project, and the worktree after a
     * slash). It opens read-only, as an archived chat takes no messages.
     * An archived task is one too, its conversation ([agentId]) under the
     * task's name, with its [taskId]: it comes back through its task, and
     * its [place] is empty, the row saying Tasks in its stead.
     */
    data class Archived(val agentId: String, val title: String?, val place: String, val taskId: String? = null) : AgentFeedRow {
        override val key get() = "archived-$agentId"
    }
}

/** One of home's fixed places, a page of the phone's own: Activity, Artifacts, Plugins or Pipelines. */
val AgentFeedRow.homePage: Boolean
    get() = this is AgentFeedRow.Feed || this == AgentFeedRow.Artifacts || this == AgentFeedRow.Plugins ||
        this == AgentFeedRow.Pipelines

enum class ConversationKind { Bot, Task, Project, Subtask }

/**
 * What a home row's archive asks the computer to archive
 * ([AgentSession.archive]): a task (`task`, its task ID), one conversation
 * (`agent`, its agent ID: a project's chat or a subtask) or a worktree's
 * workspace (`workspace`, its workspace ID, with its chats). Desktop
 * archives the same ones from a conversation's tab or its sidebar: a task
 * only where the person may (`canArchive`), its subtasks likewise, a bot's
 * subtasks always, and never a bot itself.
 */
@Immutable
data class ArchiveTarget(val kind: String, val id: String)

/** What a project's folder wears (API.md "Projects", `avatar`). */
@Immutable
sealed interface FolderMark {
    /** The project picture the person chose or the agent made, read from [path] over its [thumbhash]. */
    data class Picture(val path: String, val thumbhash: String?) : FolderMark

    /** The built-in home project (`{ "kind": "home" }`): desktop's home glyph; it has no picture. */
    data object Home : FolderMark

    /** No picture: the placeholder the project's ID picks, as everything else without one wears. */
    data class Placeholder(val seed: String) : FolderMark

    companion object {
        /**
         * [project]'s mark from its `avatar`: `kind: "image"` is a picture
         * at `GET /v0/projects/:id/avatar`, `kind: "home"` the home
         * project; null or anything else is no picture. The wire carries
         * no URL (desktop's `avatar.url` is its own renderer's projection),
         * so the picture is always the agent's own, read over the tunnel.
         */
        fun of(id: String, project: JsonObject): FolderMark {
            val avatar = project["avatar"] as? JsonObject
            return when (avatar?.string("kind")) {
                "image" -> Picture("/v0/projects/${AgentClient.escape(id)}/avatar", avatar.string("thumbhash"))
                "home" -> Home
                else -> Placeholder(id)
            }
        }
    }
}

/** Home's sections; [Tasks] is Recent, and each pin group is a [Pinned] section of its own. */
enum class AgentFeedSection(val key: String) {
    Places("places"), Bots("bots"), Pinned("pinned"), Tasks("tasks"), Projects("projects"),
    /** Happy Messaging's, each under its title: the person's channels, then their DMs. */
    Channels("channels"), DirectMessages("dms");

    /** A section with its title over it (the messaging ones); the rest have none, as on iOS. */
    val titled: Boolean get() = this == Channels || this == DirectMessages
}

/**
 * What home shows for an agent connection. [loaded] is false until a
 * snapshot (cached or read) is in. [archived] is home's archive, the
 * projects' archived chats and the archived tasks, apart from [rows], so
 * search and the chime never count it.
 */
@Immutable
data class AgentFeed(
    val loaded: Boolean = false,
    val rows: List<AgentFeedRow> = emptyList(),
    /** The person's pins as shown, changes made here included; null where the server has none (no Pin to offer). */
    val pins: TaskPins? = null,
    val archived: List<AgentFeedRow.Archived> = emptyList(),
) {
    val conversations: List<AgentFeedRow.Conversation> get() = rows.filterIsInstance<AgentFeedRow.Conversation>()

    /** The name home shows for [agentId]'s row; null if home has no row for it or the row has no name yet. */
    fun title(agentId: String): String? = rows.firstNotNullOfOrNull { row ->
        (row as? AgentFeedRow.Conversation)?.takeIf { it.agentId == agentId }?.title
    }

    companion object {
        val Empty = AgentFeed()

        /**
         * iOS's home (SidebarRows.swift), in the agent's own orders, never
         * by activity, so nothing moves while nothing is done: desktop's places
         * (Activity, Artifacts, Plugins, Pipelines; the phone's drawer's
         * order), then the bots (catalog order; on Happy Cloud every bot is
         * the caller's own conversation, the Chief of Staff's too), then
         * the person's pin groups, each a card under its title with its
         * tasks in its order (none while collapsed), then Recent: the tasks
         * in the person's list in no group, by when they were last active
         * or came back from a group, newest first
         * (happy-cluster docs/pinned-tasks.md, "Recent order"). Where the
         * server has no pins ([pins] null) the tasks are in the person's
         * list order, with no heading. Then the
         * projects, each a folder over its root workspace's conversations,
         * then each worktree's folder over its own. Under each conversation, its active subtasks, at most two
         * levels (API.md, "Agents"); a worktree a bot's or task's subtask
         * works in is listed under that subtask only. Archived ones and
         * hidden subagents are left out, and the projects altogether while
         * the person hides them on the desktop
         * ([AgentCatalog.projectsHidden]). Surfaces are no rows (desktop
         * c17b54ce): they open from links and search. What this phone has
         * on its way ([intents]) shows already: a chat read has no dot, a
         * task, bot or subtask archived is gone, a task or bot renamed
         * wears its new name, a chat brought back from the archive stands in
         * its project at its own order key, and a task brought back stands
         * in the person's list again.
         *
         * Apart from the rows, home's archive ([AgentFeed.archived]): the
         * projects' top-level chats archived on the computer or here, at
         * most [ARCHIVED_LIMIT] of them and left out with the projects, and
         * the archived tasks the person may bring back (desktop's Tasks
         * heading), all newest first, one archived here before the computer
         * dated it the newest of all.
         */
        fun derive(
            catalog: AgentCatalog,
            git: Map<String, WorkspaceLineChanges> = emptyMap(),
            /** Happy Cloud's counts by task and subtask, in place of [git]'s by workspace. */
            taskChanges: TaskLineChanges = TaskLineChanges(),
            intents: IntentOverlay = IntentOverlay(),
            /** The Feed's unread count; null where there is no Feed. */
            feedUnread: Int? = null,
            /** Team members read so far ([TeamDirectory]), whose faces their tasks wear. */
            users: Map<String, TeamUser> = emptyMap(),
            /** The connection has plugins: a Plugins row under Artifacts. */
            plugins: Boolean = false,
            /** The server runs pipelines: a Pipelines row under Plugins. */
            pipelines: Boolean = false,
            /** The pins to show, changes made here applied ([PinChange]); null where the server has none. */
            pins: TaskPins? = catalog.pins(),
            /** `returnedAt` by task for those a change made here put back in Recent, over their memberships'. */
            returned: Map<String, Long> = emptyMap(),
            /** Happy Messaging's channels and DMs, where the server has it: their sections after everything else. */
            messaging: com.slopus.happy.messaging.MessagingList? = null,
        ): AgentFeed {
            if (!catalog.loaded) return Empty
            val removed = intents.removed
            val rows = ArrayList<AgentFeedRow>()
            val shown = HashSet<String>()
            val owners = catalog.rootOwners()

            fun active(resource: JsonObject) = !resource.isArchived() && (resource.string("status") ?: "active") == "active"

            /** Adds the conversation's row and its subtasks'; whether it is running. */
            fun agentRows(
                agentId: String, title: String?, kind: ConversationKind, depth: Int,
                picture: String? = null, thumbhash: String? = null, parentId: String? = null, nesting: Int = 0,
                seed: String? = null, happy: Boolean = false, taskId: String? = null, pinGroupId: String? = null, draft: Boolean = false,
                /** A bot muted on the desktop: listed, its subtasks too, without activity or unread (iOS SidebarRows' `muted`). */
                muted: Boolean = false,
                archive: ArchiveTarget? = null,
                /** Its subtasks may be archived: a bot's always, a task's where the task may be. */
                subtasksArchivable: Boolean = false,
            ): Boolean {
                if (agentId in removed) return false
                val agent = catalog.agents[agentId] ?: return false
                val wire = AgentCatalog.decodeAgent(agent) ?: return false
                if ((wire.archived && agentId !in intents.restored) || !wire.visible || !shown.add(agentId)) return false
                val at = rows.size
                rows += AgentFeedRow.Conversation(
                    agentId = agentId,
                    title = title?.takeIf { it.isNotBlank() } ?: wire.title?.takeIf { it.isNotBlank() },
                    kind = kind,
                    depth = depth,
                    picture = picture,
                    thumbhash = thumbhash,
                    seed = seed,
                    happy = happy,
                    working = !muted && wire.working,
                    unread = !muted && wire.unread != null && agentId !in intents.read,
                    blocked = !muted && wire.pendingQuestionId != null,
                    activityAt = wire.unread?.since ?: wire.updatedAt,
                    parentId = parentId,
                    waiting = !muted && wire.wait != null,
                    workspaceId = catalog.conversationOf(wire, owners),
                    lineChanges = (
                        taskId?.let(taskChanges.tasks::get)
                            ?: taskChanges.agents[agentId]?.takeIf { kind == ConversationKind.Subtask }
                            ?: wire.workspaceId?.let(git::get)
                        )?.takeIf { it.visible },
                    taskId = taskId,
                    pinGroupId = pinGroupId,
                    draft = draft,
                    archive = archive,
                )
                var delegating = false
                if (nesting < 2) {
                    for (child in (agent["subtasks"] as? JsonArray).orEmpty()) {
                        val childId = (child as? JsonObject)?.string("id") ?: continue
                        val childArchive = ArchiveTarget("agent", childId).takeIf { subtasksArchivable }
                        if (agentRows(childId, null, ConversationKind.Subtask, depth + 1, parentId = agentId, nesting = nesting + 1, muted = muted, archive = childArchive, subtasksArchivable = subtasksArchivable)) delegating = true
                    }
                }
                val row = rows[at] as AgentFeedRow.Conversation
                if (delegating) rows[at] = row.copy(delegating = true)
                return (rows[at] as AgentFeedRow.Conversation).running
            }

            /** Marks the folder at [at] running when a conversation listed after it runs and none waits on a question. */
            fun folderActivity(at: Int) {
                val under = rows.subList(at + 1, rows.size).filterIsInstance<AgentFeedRow.Conversation>()
                if (under.none { it.blocked } && under.any { it.running }) rows[at] = (rows[at] as AgentFeedRow.Folder).copy(running = true)
            }

            fun section(section: AgentFeedSection, body: () -> Unit) {
                val at = rows.size
                rows += AgentFeedRow.Section(section)
                body()
                if (rows.size == at + 1) rows.removeAt(at)
            }

            val bots = catalog.bots.values.filter(::active).sortedWith(byOrderKey)
            // One brought back from the archive here is in the list again before the computer says so.
            fun listed(task: JsonObject) = active(task) || task.string("id") in intents.restored
            val pinned = pins?.pinned.orEmpty()
            val joined = catalog.memberships.values.filter { it.string("taskId") !in pinned }
            val tasks = (if (pins == null) joined.sortedWith(byOrderKey) else joined.sortedWith(byRecent(catalog, returned)))
                .mapNotNull { membership -> membership.string("taskId")?.let(catalog.tasks::get)?.takeIf(::listed) }
            val groupTasks = pins?.groups.orEmpty().associate { group ->
                group.id to group.tasks.mapNotNull { pin -> catalog.tasks[pin.taskId]?.takeIf(::listed) }
            }
            // The worktrees bots' and tasks' subtasks work in: listed under those subtasks, not again under their project.
            val owned = HashSet<String>()
            fun collect(agentId: String) {
                for (child in (catalog.agents[agentId]?.get("subtasks") as? JsonArray).orEmpty()) {
                    val id = (child as? JsonObject)?.string("id") ?: continue
                    (catalog.agents[id] ?: child).string("workspaceId")?.let(owned::add)
                    collect(id)
                }
            }
            (bots + tasks + groupTasks.values.flatten()).forEach { owner -> (owner["agent"] as? JsonObject)?.string("id")?.let(::collect) }

            /** A bot's row and its subtasks', as the Bots list draws it. */
            fun botRows(bot: JsonObject) {
                val agentId = (bot["agent"] as? JsonObject)?.string("id") ?: return
                val id = bot.string("id") ?: return
                // Hidden or muted on the desktop, as its sidebar has it (desktop 731c8bbc, 1dc8b566).
                if (DesktopSettings.botHidden(catalog.settingValues, id) || id in removed) return
                val avatar = bot["avatar"] as? JsonObject
                val picture = avatar?.let { "/v0/bots/${AgentClient.escape(id)}/avatar" }
                val happy = bot.string("systemKey") == "chief_of_staff"
                agentRows(
                    agentId, intents.titles[id] ?: bot.string("name"), ConversationKind.Bot, 0, picture, avatar?.string("thumbhash"), seed = id, happy = happy,
                    muted = DesktopSettings.botMuted(catalog.settingValues, id),
                    subtasksArchivable = true,
                )
            }

            // The drawer's order (Steve): Activity, Artifacts, then Plugins and Pipelines.
            section(AgentFeedSection.Places) {
                feedUnread?.let { rows += AgentFeedRow.Feed(it) }
                rows += AgentFeedRow.Artifacts
                if (plugins) rows += AgentFeedRow.Plugins
                if (pipelines) rows += AgentFeedRow.Pipelines
            }
            section(AgentFeedSection.Bots) { bots.forEach(::botRows) }
            /** A task's row and its subtasks', in Recent or its pin group. */
            fun taskRows(task: JsonObject, pinGroupId: String?) {
                val agentId = (task["agent"] as? JsonObject)?.string("id") ?: return
                val id = task.string("id")
                if (id != null && id in removed) return
                // Desktop's `canArchive`: absent on a computer that doesn't say, where the task is the person's own.
                val archivable = (task["canArchive"] as? JsonPrimitive)?.booleanOrNull != false
                // In a team a task wears its author's face (iOS a2597f4d6): the person's own from the profile,
                // another member's as read, else that member's placeholder.
                val author = task.string("ownerUserId")?.takeIf { catalog.userId != null }
                val photo = when (author) {
                    null -> null
                    catalog.userId -> catalog.profilePhoto
                    else -> users[author]?.photo
                }
                agentRows(
                    agentId, id?.let(intents.titles::get) ?: task.string("name"), ConversationKind.Task, 0,
                    picture = author?.takeIf { photo != null }?.let(TeamUser::photoPath), thumbhash = photo, seed = author ?: id ?: agentId,
                    taskId = id, pinGroupId = pinGroupId,
                    draft = (task["draft"] as? JsonPrimitive)?.content == "true",
                    archive = id?.takeIf { archivable }?.let { ArchiveTarget("task", it) },
                    subtasksArchivable = archivable,
                )
            }
            // Each group a card under its title, which stays while collapsed and the card has nothing else.
            pins?.groups.orEmpty().forEach { group ->
                rows += AgentFeedRow.Section(AgentFeedSection.Pinned, group.id)
                val listed = groupTasks[group.id].orEmpty()
                rows += AgentFeedRow.PinGroupHeader(group.id, group.name, group.icon, group.collapsed, listed.size)
                if (!group.collapsed) listed.forEach { taskRows(it, group.id) }
            }
            section(AgentFeedSection.Tasks) {
                if (pins != null) rows += AgentFeedRow.RecentHeading
                val at = rows.size
                tasks.forEach { taskRows(it, null) }
                // A heading with nothing under it goes.
                if (rows.size == at && pins != null) rows.removeAt(at - 1)
            }
            if (!catalog.projectsHidden) section(AgentFeedSection.Projects) {
                // A project moved here stands where it was put until the computer has moved it.
                val projectOrder = intents.projectMoves.fold(catalog.projects.values.filter(::active).sortedWith(byOrderKey)) { list, move -> placed(list, move.projectId, move.afterId) }
                projectOrder.forEach { project ->
                    val id = project.string("id") ?: return@forEach
                    val projectAt = rows.size
                    rows += AgentFeedRow.Folder(
                        id, project.string("name").orEmpty(), 0, FolderMark.of(id, project), lineChanges = git[id]?.takeIf { it.visible },
                        workspaces = project.string("worktreeSupport") == "supported",
                    )
                    fun series(owner: JsonObject, depth: Int) {
                        val listed = (owner["agents"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
                        // A chat brought back here stands in its own place before the computer lists it again.
                        val ownerId = owner.string("id")
                        val back = intents.restored.mapNotNull { restored ->
                            catalog.agents[restored]?.takeIf { it.string("workspaceId") == ownerId && listed.none { l -> l.string("id") == restored } }
                        }
                        val restoredHere = back.fold(listed) { series, agent -> AgentCatalog.inOrder(series, agent) }
                        // A chat moved here stands where it was put until the computer has moved it.
                        val ordered = intents.moves.filter { it.owner == ownerId }.fold(restoredHere, ::moved)
                        ordered.forEach { embedded ->
                            val agentId = embedded.string("id") ?: return@forEach
                            // A workspace-bound subtask shows under the work that made it.
                            if (catalog.agents[agentId]?.get("subtask")?.toString() == "true") return@forEach
                            agentRows(agentId, null, ConversationKind.Project, depth, archive = ArchiveTarget("agent", agentId), subtasksArchivable = true)
                        }
                    }
                    series(project, 1)
                    catalog.workspaces.values
                        // One archiving here is gone at once, with its chats.
                        .filter { it.string("projectId") == id && it.string("id") != id && active(it) && it.string("id") !in owned && it.string("id") !in removed }
                        .sortedWith(byOrderKey)
                        .forEach { workspace ->
                            val workspaceAt = rows.size
                            val workspaceId = workspace.string("id").orEmpty()
                            rows += AgentFeedRow.Folder(
                                workspaceId, workspace.string("name").orEmpty(), 1, lineChanges = git[workspaceId]?.takeIf { it.visible },
                                archive = ArchiveTarget("workspace", workspaceId),
                            )
                            series(workspace, 2)
                            folderActivity(workspaceAt)
                        }
                    folderActivity(projectAt)
                }
            }
            if (messaging?.available == true) {
                rows += AgentFeedRow.Section(AgentFeedSection.Channels)
                messaging.named.forEach { joined ->
                    val read = joined.read
                    rows += AgentFeedRow.Channel(joined.id, joined.channel.name.orEmpty(), joined.channel.isPrivate, read.unread, read.mentions, read.markedUnread, joined.membership.notify)
                }
                rows += AgentFeedRow.MessagingAdd(AgentFeedSection.Channels)
                rows += AgentFeedRow.Section(AgentFeedSection.DirectMessages)
                messaging.dms.forEach { joined ->
                    val read = joined.read
                    val people = joined.channel.others(catalog.userId).map { id -> users[id] ?: TeamUser(id) }
                    rows += AgentFeedRow.DirectMessage(joined.id, people, read.unread, read.mentions, read.markedUnread, joined.membership.notify)
                }
                rows += AgentFeedRow.MessagingAdd(AgentFeedSection.DirectMessages)
            }
            // Each with when it was archived, so the chats and the tasks sort as one archive.
            val archivedChats: List<Pair<Long, AgentFeedRow.Archived>> = if (catalog.projectsHidden) emptyList() else {
                // Where each place's chats were: a project's name, a worktree's after its project's and a slash.
                val places = HashMap<String, String>()
                catalog.projects.values.filter(::active).forEach { project ->
                    val id = project.string("id") ?: return@forEach
                    val name = project.string("name").orEmpty()
                    places[id] = name
                    catalog.workspaces.values
                        .filter { it.string("projectId") == id && it.string("id") != id && active(it) && it.string("id") !in owned }
                        .forEach { workspace -> workspace.string("id")?.let { places[it] = "$name / ${workspace.string("name").orEmpty()}" } }
                }
                catalog.agents.values.asSequence()
                    // Read only what can be in the archive: an archived chat (or one being archived), or one archiving here, of a listed place.
                    .filter { agent ->
                        val id = agent.string("id")
                        id != null && id !in intents.restored && (agent.isArchived() || id in removed) &&
                            agent.string("workspaceId") in places
                    }
                    .mapNotNull(AgentCatalog::decodeAgent)
                    // A subtask is opened by the work that made it, never on its own (desktop's palette).
                    .filter { it.parentAgentId == null && !it.subtask && it.visible }
                    .sortedWith(compareByDescending<WireAgent> { it.archivedAt ?: it.archivingAt ?: Long.MAX_VALUE }.thenBy { it.id })
                    .take(ARCHIVED_LIMIT)
                    .mapNotNull { agent -> agent.workspaceId?.let(places::get)?.let { place -> (agent.archivedAt ?: agent.archivingAt ?: Long.MAX_VALUE) to AgentFeedRow.Archived(agent.id, agent.title?.takeIf(String::isNotBlank), place) } }
                    .toList()
            }
            // The archived tasks the person may bring back, as desktop's Tasks heading lists them: in their list or not,
            // and whether the projects are hidden or not.
            val archivedTasks = catalog.tasks.values.mapNotNull { task ->
                val id = task.string("id")?.takeUnless { listed(task) } ?: return@mapNotNull null
                if ((task["canArchive"] as? JsonPrimitive)?.booleanOrNull == false) return@mapNotNull null
                val agentId = (task["agent"] as? JsonObject)?.string("id") ?: return@mapNotNull null
                val name = (intents.titles[id] ?: task.string("name"))?.takeIf(String::isNotBlank)
                val at = (task["archivedAt"] as? JsonPrimitive)?.longOrNull ?: (task["archivingAt"] as? JsonPrimitive)?.longOrNull ?: Long.MAX_VALUE
                at to AgentFeedRow.Archived(agentId, name, "", taskId = id)
            }
            val archived = (archivedChats + archivedTasks)
                .sortedWith(compareByDescending<Pair<Long, AgentFeedRow.Archived>> { it.first }.thenBy { it.second.agentId })
                .map { it.second }
            return AgentFeed(loaded = true, rows = rows, pins = pins, archived = archived)
        }

        /**
         * Recent's order: `max(agent.lastActivityAt, membership.returnedAt)`
         * newest first, then by task ID (docs/pinned-tasks.md), [returned]
         * standing in for a membership's `returnedAt` until the server's comes.
         */
        private fun byRecent(catalog: AgentCatalog, returned: Map<String, Long>): Comparator<JsonObject> {
            fun recentAt(membership: JsonObject): Long {
                val taskId = membership.string("taskId")
                val agentId = (catalog.tasks[taskId]?.get("agent") as? JsonObject)?.string("id")
                val active = (agentId?.let(catalog.agents::get)?.get("lastActivityAt") as? JsonPrimitive)?.longOrNull ?: 0
                val back = returned[taskId] ?: (membership["returnedAt"] as? JsonPrimitive)?.longOrNull ?: 0
                return maxOf(active, back)
            }
            return compareByDescending<JsonObject>(::recentAt).thenBy { it.string("taskId") }
        }

        /** How many of the newest archived chats home lists: the computer's own bound on `archivedAgents`. */
        const val ARCHIVED_LIMIT = 200

        private val byOrderKey = compareBy<JsonObject>({ it.string("orderKey") ?: "\uFFFF" }, { it.string("id") ?: it.string("taskId") })

        /**
         * An owner's [series] with [move]'s chat after its anchor, or first, as
         * the computer will put it (`POST /v0/agents/:agentId/reorder`). The
         * same move made twice changes nothing more; a move whose chat or
         * anchor the list no longer holds leaves it as it is.
         */
        internal fun moved(series: List<JsonObject>, move: IntentOverlay.Move): List<JsonObject> = placed(series, move.agentId, move.afterId)

        /** [list] with the entry [id] after the entry [afterId], or first when it is null; as it is when either is not in it. */
        internal fun placed(list: List<JsonObject>, id: String, afterId: String?): List<JsonObject> {
            val moving = list.firstOrNull { it.string("id") == id } ?: return list
            val rest = list.filter { it !== moving }
            val at = if (afterId == null) 0 else rest.indexOfFirst { it.string("id") == afterId }.takeIf { it >= 0 }?.plus(1) ?: return list
            return rest.subList(0, at) + moving + rest.subList(at, rest.size)
        }

        /** [next] with every row equal to one in [previous] kept as that instance, so Compose skips it. */
        fun reuse(previous: AgentFeed?, next: AgentFeed): AgentFeed {
            if (previous == null) return next
            if (previous == next) return previous
            val old = previous.rows.associateBy { it.key }
            val archived = if (next.archived == previous.archived) previous.archived else {
                val kept = previous.archived.associateBy { it.key }
                next.archived.map { row -> kept[row.key]?.takeIf { it == row } ?: row }
            }
            return next.copy(rows = next.rows.map { row -> old[row.key]?.takeIf { it == row } ?: row }, archived = archived)
        }
    }
}

/** The Chief of Staff's name as the computer calls it: the `chief_of_staff` bot's ([AgentFeedRow.Conversation.happy]); null until listed or unnamed. */
fun AgentFeed.chiefOfStaffName(): String? =
    rows.firstNotNullOfOrNull { row -> (row as? AgentFeedRow.Conversation)?.takeIf { it.happy }?.title?.takeIf { it.isNotBlank() } }

