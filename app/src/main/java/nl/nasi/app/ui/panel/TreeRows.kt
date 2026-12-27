package nl.nasi.app.ui.panel

import nl.nasi.app.data.nas.NasPath

/** Eén regel in de boom zoals die op het scherm staat. */
sealed interface TreeRow {
    val key: String
    val depth: Int

    data class Folder(val path: NasPath, override val depth: Int, val expanded: Boolean) : TreeRow {
        override val key = path.toUriString()
    }

    data class Busy(val parent: NasPath, override val depth: Int) : TreeRow {
        override val key = "busy:${parent.toUriString()}"
    }

    data class Failed(val parent: NasPath, val message: String, override val depth: Int) : TreeRow {
        override val key = "failed:${parent.toUriString()}"
    }

    data class Empty(val parent: NasPath, override val depth: Int) : TreeRow {
        override val key = "empty:${parent.toUriString()}"
    }
}

fun treeRows(roots: List<NasPath>, state: TreeState): List<TreeRow> = buildList {
    fun add(folder: NasPath, depth: Int) {
        val expanded = folder in state.expanded
        add(TreeRow.Folder(folder, depth, expanded))
        if (!expanded) return
        when (val children = state.children[folder]) {
            null, Children.Loading -> add(TreeRow.Busy(folder, depth + 1))
            is Children.Failed -> add(TreeRow.Failed(folder, children.message, depth + 1))
            is Children.Loaded ->
                if (children.folders.isEmpty()) add(TreeRow.Empty(folder, depth + 1))
                else children.folders.forEach { add(it, depth + 1) }
        }
    }
    roots.forEach { add(it, 0) }
}
