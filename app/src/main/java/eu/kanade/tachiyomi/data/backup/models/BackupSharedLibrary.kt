package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** In a backup that was made to be given to someone else. */
@Serializable
class BackupSharedLibrary(
    @ProtoNumber(1) val extensions: List<BackupSharedExtension> = emptyList(),
)

/** @property storeUrl where it can be installed from, blank if that isn't known. */
@Serializable
class BackupSharedExtension(
    @ProtoNumber(1) val pkgName: String,
    @ProtoNumber(2) val name: String,
    @ProtoNumber(3) val storeUrl: String = "",
)
