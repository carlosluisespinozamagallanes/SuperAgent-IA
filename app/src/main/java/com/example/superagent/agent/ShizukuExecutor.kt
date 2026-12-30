package com.example.superagent.agent

import android.content.Context
import android.content.pm.PackageManager
import java.io.BufferedReader
import java.io.InputStreamReader

object ShizukuExecutor {
    const val PACKAGE = "moe.shizuku.privileged.api"

    fun isInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun runShell(command: String): ShellOut {
        var result = tryRun("rish", "-c", command)
        val err = result.error
        if (result.exitCode == -1 && err != null && err.contains("No such file or directory")) {
            result = tryRun("sh", "-c", command)
        }
        return result
    }

    private fun tryRun(vararg cmd: String): ShellOut {
        return try {
            val process = Runtime.getRuntime().exec(cmd)
            val out = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val err = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = try { process.waitFor() } catch (e: InterruptedException) { -1 }
            ShellOut(code, out, err.takeIf { it.isNotBlank() })
        } catch (e: Exception) {
            ShellOut(-1, "", e.message)
        }
    }
}
