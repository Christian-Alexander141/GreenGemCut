package org.greengemcut.plugin

import com.intellij.ide.BrowserUtil
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.diagnostic.ErrorReportSubmitter
import com.intellij.openapi.diagnostic.IdeaLoggingEvent
import com.intellij.openapi.diagnostic.SubmittedReportInfo
import com.intellij.openapi.extensions.PluginId
import com.intellij.util.Consumer
import java.awt.Component
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * "Report on GitHub" for errors in GreenGemCut: opens a pre-filled issue in the browser.
 *
 * Nothing is sent by the IDE itself. The user sees the text on GitHub, can change or remove anything and
 * decides whether to submit it. Paths in the user's home folder are shortened to `~` beforehand.
 */
class GreenGemCutErrorReporter : ErrorReportSubmitter() {
    override fun getReportActionText(): String = GreenGemCutBundle.message("error.report.action")

    override fun getPrivacyNoticeText(): String = GreenGemCutBundle.message("error.report.privacy")

    override fun submit(
        events: Array<out IdeaLoggingEvent>,
        additionalInfo: String?,
        parentComponent: Component,
        consumer: Consumer<in SubmittedReportInfo>,
    ): Boolean {
        val versions =
            listOf(
                "GreenGemCut " + (PluginManagerCore.getPlugin(PluginId.getId(PLUGIN_ID))?.version ?: "?"),
                ApplicationInfo.getInstance().fullApplicationName + " (" + ApplicationInfo.getInstance().build.asString() + ")",
                System.getProperty("os.name") + " " + System.getProperty("os.version"),
                "Java " + System.getProperty("java.runtime.version"),
            )
        val report =
            ErrorReport(
                message = events.firstOrNull()?.message,
                stackTraces = events.map { it.throwableText },
                description = additionalInfo,
                versions = versions,
            )
        BrowserUtil.browse(report.issueUrl(System.getProperty("user.home")))
        consumer.consume(SubmittedReportInfo(SubmittedReportInfo.SubmissionStatus.NEW_ISSUE))
        return true
    }

    private companion object {
        const val PLUGIN_ID = "org.greengemcut"
    }
}

/** Text of an error report as a GitHub "new issue" address; kept apart from the platform so that it can be tested. */
internal data class ErrorReport(
    val message: String?,
    val stackTraces: List<String>,
    val description: String?,
    val versions: List<String>,
) {
    fun issueUrl(userHome: String?): String {
        fun clean(text: String) = if (userHome.isNullOrBlank() || userHome.length < 2) text else text.replace(userHome, "~")

        val title = clean(message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() } ?: firstLine())
        val head =
            buildString {
                append(GreenGemCutBundle.message("report.whatHappened")).append("\n\n")
                append(
                    clean(
                        description?.takeIf { it.isNotBlank() }?.take(DESCRIPTION_LENGTH)
                            ?: GreenGemCutBundle.message("report.descriptionPlaceholder"),
                    ),
                ).append("\n\n")
                append(GreenGemCutBundle.message("report.versions")).append("\n\n")
                versions.forEach { append("- ").append(it).append('\n') }
                append("\n").append(GreenGemCutBundle.message("report.errorMessage")).append("\n\n```\n")
            }
        // GitHub accepts addresses up to about 8000 characters; the stack trace is cut to fit.
        val traces = clean(stackTraces.joinToString("\n\n"))
        val encodedTitle = encode(GreenGemCutBundle.message("report.title", title).take(TITLE_LENGTH))

        fun body(keep: Int) =
            head + (if (keep >= traces.length) traces else traces.take(keep) + "\n" + GreenGemCutBundle.message("report.truncated")) +
                "\n```\n"
        var keep = traces.length
        while (keep > 0 && encodedTitle.length + encode(body(keep)).length > MAX_ENCODED_LENGTH) keep = keep * 4 / 5
        return "$NEW_ISSUE?title=$encodedTitle&body=${encode(body(keep))}"
    }

    private fun firstLine(): String =
        stackTraces.firstOrNull()?.lineSequence()?.firstOrNull()?.trim().orEmpty().ifEmpty {
            GreenGemCutBundle.message("report.unknown")
        }

    private fun encode(text: String) = URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20")

    companion object {
        const val NEW_ISSUE = "https://github.com/Christian-Alexander141/GreenGemCut/issues/new"
        const val MAX_ENCODED_LENGTH = 7000
        const val TITLE_LENGTH = 120
        const val DESCRIPTION_LENGTH = 2000
    }
}
