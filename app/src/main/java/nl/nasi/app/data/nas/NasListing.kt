package nl.nasi.app.data.nas

import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation

private const val DIRECTORY = 0x10L

/** Zet de regels van smbj om in [NasEntry]'s, zonder verborgen bestanden. */
internal fun toEntries(folder: NasPath, infos: List<FileIdBothDirectoryInformation>): List<NasEntry> = infos
    .filter { NasPath.isValidName(it.fileName) && !HiddenFiles.isHidden(it.fileName, it.fileAttributes) }
    .map { info ->
        val isFolder = info.fileAttributes and DIRECTORY != 0L
        NasEntry(
            path = folder.child(info.fileName),
            isFolder = isFolder,
            size = if (isFolder) 0L else info.endOfFile,
            modified = info.lastWriteTime.toEpochMillis(),
        )
    }
    .sortedForDisplay()
