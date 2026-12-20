package com.kaifalvi.recfree

data class SubtitleCue(var startMs: Long, var endMs: Long, var text: String)

/**
 * Generates subtitles using an on-device speech model ONLY (Part 15: "Do
 * not require a cloud AI service. Optional AI-powered features must use
 * locally available models or remain disabled."). No model ships with
 * RecFree by default — this interface exists so a locally downloaded model
 * can be plugged in later without touching call sites. Until one is wired
 * up, generate() simply returns an empty list rather than fabricating a
 * fake transcription.
 */
interface OfflineSpeechRecognizer {
    fun transcribe(audioPath: String): List<SubtitleCue>
}

class NoOpSpeechRecognizer : OfflineSpeechRecognizer {
    override fun transcribe(audioPath: String): List<SubtitleCue> = emptyList()
}

class SubtitleManager(private val recognizer: OfflineSpeechRecognizer = NoOpSpeechRecognizer()) {

    private val cues = mutableListOf<SubtitleCue>()

    fun generateFromAudio(audioPath: String): List<SubtitleCue> {
        val generated = recognizer.transcribe(audioPath)
        cues.clear()
        cues.addAll(generated)
        return cues
    }

    fun editCue(index: Int, newText: String) {
        if (index in cues.indices) cues[index].text = newText
    }

    fun addCue(cue: SubtitleCue) = cues.add(cue)
    fun removeCue(index: Int) {
        if (index in cues.indices) cues.removeAt(index)
    }

    fun allCues(): List<SubtitleCue> = cues.toList()

    /** Exports cues as a standard .srt file for use by any player or editor. */
    fun exportSrt(): String = buildString {
        cues.forEachIndexed { i, cue ->
            appendLine(i + 1)
            appendLine("${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}")
            appendLine(cue.text)
            appendLine()
        }
    }

    private fun formatSrtTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val millis = ms % 1000
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", h, m, s, millis)
    }
}
