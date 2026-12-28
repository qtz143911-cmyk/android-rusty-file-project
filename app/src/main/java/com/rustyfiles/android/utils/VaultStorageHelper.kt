package com.rustyfiles.android.utils

import android.os.Environment
import com.rustyfiles.android.storage.FileTransferManager
import com.rustyfiles.android.storage.TransferClipboard
import com.rustyfiles.android.storage.TransferMode
import java.io.File

data class VaultMoveResult(
    val movedCount: Int,
    val skippedCount: Int,
    val movedFromPaths: List<String>
)

object VaultStorageHelper {
    const val VAULT_DIR_NAME = ".rustyfiles_vault"

    fun getVaultDir(): File {
        val base = Environment.getExternalStorageDirectory() ?: File("/storage/emulated/0")
        return File(base, VAULT_DIR_NAME).apply {
            mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) {
                try {
                    nomedia.createNewFile()
                } catch (_: Exception) {
                }
            }
        }
    }

    /** Returns false when trying to move the Vault itself, something already inside it, or an ancestor containing it. */
    fun canMoveIntoVault(sourcePath: String, vaultDirPath: String): Boolean {
        val src = sourcePath.trimEnd('/', '\\')
        val vault = vaultDirPath.trimEnd('/', '\\')
        if (src.isEmpty() || vault.isEmpty()) return false
        if (src == vault) return false
        if (src.startsWith("$vault/")) return false
        if (vault.startsWith("$src/")) return false
        return true
    }

    fun isInsideVault(path: String, vaultDirPath: String): Boolean {
        val p = path.trimEnd('/', '\\')
        val vault = vaultDirPath.trimEnd('/', '\\')
        return p == vault || p.startsWith("$vault/")
    }

    fun moveTargetsToVault(sources: List<File>, vaultDir: File): VaultMoveResult {
        if (!vaultDir.exists()) vaultDir.mkdirs()
        val nomedia = File(vaultDir, ".nomedia")
        if (!nomedia.exists()) {
            try {
                nomedia.createNewFile()
            } catch (_: Exception) {
            }
        }
        var moved = 0
        var skipped = 0
        val oldPaths = mutableListOf<String>()
        for (src in sources) {
            if (!src.exists() || !canMoveIntoVault(src.canonicalPath, vaultDir.canonicalPath)) {
                skipped++
                continue
            }
            val result = runCatching {
                FileTransferManager.executeTransfer(
                    TransferClipboard(
                        sourcePath = src.absolutePath,
                        name = src.name,
                        isDir = src.isDirectory,
                        mode = TransferMode.CUT
                    ),
                    vaultDir.absolutePath
                )
            }
            if (result.isSuccess) {
                moved++
                oldPaths.add(src.absolutePath)
            } else {
                skipped++
            }
        }
        return VaultMoveResult(movedCount = moved, skippedCount = skipped, movedFromPaths = oldPaths)
    }
}
