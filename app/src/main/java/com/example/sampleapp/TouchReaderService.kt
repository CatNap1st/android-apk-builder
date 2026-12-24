package com.example.sampleapp

import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.concurrent.thread
import kotlin.system.exitProcess

class TouchReaderService : ITouchReaderService.Stub() {

    @Volatile
    private var running = false
    private var process: Process? = null

    override fun startReading(callback: ITouchCallback) {
        if (running) return
        running = true

        thread(isDaemon = true) {
            val bounds = readAxisMax()
            val maxX = bounds.first.coerceAtLeast(1)
            val maxY = bounds.second.coerceAtLeast(1)

            val proc = ProcessBuilder("getevent", "-l").redirectErrorStream(true).start()
            process = proc
            val reader = BufferedReader(InputStreamReader(proc.inputStream))

            var curX = -1
            var curY = -1
            var dirty = false

            while (running) {
                val line = reader.readLine() ?: break
                when {
                    line.contains("ABS_MT_POSITION_X") -> {
                        parseHexValue(line)?.let {
                            curX = it
                            dirty = true
                        }
                    }
                    line.contains("ABS_MT_POSITION_Y") -> {
                        parseHexValue(line)?.let {
                            curY = it
                            dirty = true
                        }
                    }
                    line.contains("SYN_REPORT") && dirty && curX >= 0 && curY >= 0 -> {
                        dirty = false
                        runCatching {
                            callback.onTouch(curX.toFloat() / maxX, curY.toFloat() / maxY)
                        }
                    }
                }
            }
        }
    }

    override fun destroy() {
        running = false
        process?.destroy()
        exitProcess(0)
    }

    private fun readAxisMax(): Pair<Int, Int> {
        var maxX = 1080
        var maxY = 2400
        runCatching {
            val proc = ProcessBuilder("getevent", "-p").redirectErrorStream(true).start()
            val maxRegex = Regex("""max\s+(\d+)""")
            proc.inputStream.bufferedReader().forEachLine { line ->
                if (line.contains("0035") || line.contains("ABS_MT_POSITION_X")) {
                    maxRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { maxX = it }
                } else if (line.contains("0036") || line.contains("ABS_MT_POSITION_Y")) {
                    maxRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { maxY = it }
                }
            }
            proc.waitFor()
        }
        return maxX to maxY
    }

    private fun parseHexValue(line: String): Int? {
        val token = line.trim().substringAfterLast(' ')
        return token.toLongOrNull(16)?.toInt()
    }
}
