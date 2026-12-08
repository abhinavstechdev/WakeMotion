package com.example

import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.FontMetrics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders deterministic, high-DPI UI preview screenshots directly from WakeMotion's
 * Color.kt palette, bundled TTF typography (Inter & JetBrains Mono), 5x7 dot-matrix glyphs,
 * and screen layouts into `docs/screenshots/`.
 */
class ScreenshotGeneratorTest {

    companion object {
        private const val W = 540
        private const val H = 1170

        // Palette matching com.example.ui.theme.Color.kt
        private val LightBg = Color(0xF5, 0xF5, 0xF5)
        private val LightCard = Color(0xFF, 0xFF, 0xFF)
        private val LightCardSec = Color(0xE8, 0xE8, 0xE8)
        private val LightText = Color(0x11, 0x11, 0x11)
        private val LightTextSec = Color(0x55, 0x55, 0x5E)
        private val LightBorder = Color(0xDC, 0xDC, 0xE2)

        private val DarkBg = Color(0x0D, 0x0D, 0x0D)
        private val DarkCard = Color(0x1A, 0x1A, 0x1A)
        private val DarkCardElev = Color(0x24, 0x24, 0x24)
        private val DarkText = Color(0xF5, 0xF5, 0xF5)
        private val DarkTextSec = Color(0x9E, 0x9E, 0xA8)
        private val DarkBorder = Color(0x2C, 0x2C, 0x33)

        private val AmoledBlack = Color(0x00, 0x00, 0x00)
        private val HeroDark = Color(0x14, 0x14, 0x17)
        private val AccentRed = Color(0xFF, 0x3B, 0x30)
        private val AccentRedSoft = Color(0xFF, 0x3B, 0x30, 0x2C)
        private val SuccessGreen = Color(0x2E, 0xCC, 0x71)
        private val SuccessGreenSoft = Color(0x2E, 0xCC, 0x71, 0x28)
        private val WarningAmber = Color(0xF5, 0xA6, 0x23)
        private val WarningAmberSoft = Color(0xF5, 0xA6, 0x23, 0x2C)
        private val InfoBlue = Color(0x4C, 0x8D, 0xFF)
        private val InfoBlueSoft = Color(0x4C, 0x8D, 0xFF, 0x2C)

        private val DOT_GLYPHS = mapOf(
            '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
            '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
            '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
            '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
            '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
            '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
            '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
            '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
            '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
            '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
            ':' to listOf("00", "00", "11", "00", "11", "00", "00"),
            '.' to listOf("00", "00", "00", "00", "00", "11", "11"),
            ' ' to listOf("000", "000", "000", "000", "000", "000", "000"),
            'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
            'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
            'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
            'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
            'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
            'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
            'G' to listOf("01110", "10001", "10000", "10111", "10001", "10001", "01110"),
            'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
            'I' to listOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
            'J' to listOf("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
            'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
            'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
            'M' to listOf("10001", "11011", "10101", "10001", "10001", "10001", "10001"),
            'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
            'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
            'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
            'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
            'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
            'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
            'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
            'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
            'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
            'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
            'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
            'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
            'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111")
        )
    }

    private val rootDir: File by lazy {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        if (File(cwd, "settings.gradle.kts").exists()) cwd else cwd.parentFile
    }

    private val outputDir: File by lazy {
        File(rootDir, "docs/screenshots").apply { mkdirs() }
    }

    private val interBase: Font by lazy {
        val f = File(rootDir, "app/src/main/res/font/inter.ttf")
        if (f.exists()) Font.createFont(Font.TRUETYPE_FONT, f) else Font("SansSerif", Font.PLAIN, 16)
    }

    private val monoBase: Font by lazy {
        val f = File(rootDir, "app/src/main/res/font/jetbrains_mono.ttf")
        if (f.exists()) Font.createFont(Font.TRUETYPE_FONT, f) else Font("Monospaced", Font.PLAIN, 16)
    }

    private fun fInter(size: Float, bold: Boolean = false): Font =
        interBase.deriveFont(if (bold) Font.BOLD else Font.PLAIN, size)

    private fun fMono(size: Float, bold: Boolean = false): Font =
        monoBase.deriveFont(if (bold) Font.BOLD else Font.PLAIN, size)

    @Test
    fun generateAllPreviewScreenshots() {
        renderAndSave("01-onboarding.png") { drawOnboarding(it) }
        renderAndSave("02-permissions.png") { drawPermissions(it) }
        renderAndSave("03-dashboard-light.png") { drawDashboard(it, dark = false) }
        renderAndSave("04-dashboard-dark.png") { drawDashboard(it, dark = true) }
        renderAndSave("05-alarms-list.png") { drawAlarmsList(it) }
        renderAndSave("06-alarm-editor.png") { drawAlarmEditor(it) }
        renderAndSave("07-challenge-selection.png") { drawChallengeSelection(it) }
        renderAndSave("08-ringing-amoled.png") { drawActiveAlarmAmoled(it, challenge = null, progress = 0, total = 0, phase = "", conf = 0) }
        renderAndSave("09-challenge-squat.png") { drawActiveAlarmAmoled(it, challenge = "SQUAT", progress = 6, total = 10, phase = "ASCENDING · FULL CYCLE VERIFIED", conf = 91) }
        renderAndSave("10-challenge-jump.png") { drawActiveAlarmAmoled(it, challenge = "JUMP", progress = 7, total = 10, phase = "LANDING VERIFIED · 248MS AIRTIME", conf = 94) }
        renderAndSave("11-challenge-run.png") { drawActiveAlarmAmoled(it, challenge = "RUN", progress = 14, total = 20, phase = "RUNNING STRIDE · 176 SPM", conf = 89) }
        renderAndSave("12-challenge-shake.png") { drawActiveAlarmAmoled(it, challenge = "SHAKE", progress = 19, total = 30, phase = "SHAKE CYCLE VERIFIED · 9.4 M/S2", conf = 88) }
        renderAndSave("13-cognitive-challenge.png") { drawCognitiveChallenge(it) }
        renderAndSave("14-challenge-complete.png") { drawChallengeComplete(it) }
        renderAndSave("15-emergency-dismiss.png") { drawEmergencyDismiss(it) }
        renderAndSave("16-wakeup-verification.png") { drawWakeVerification(it) }
        renderAndSave("17-notes-reminders.png") { drawNotesList(it) }
        renderAndSave("18-history-stats.png") { drawStatsAndHistory(it) }
        renderAndSave("19-settings.png") { drawSettings(it) }

        val files = outputDir.listFiles { _, name -> name.endsWith(".png") } ?: emptyArray()
        assertTrue("Expected 19 generated PNG screenshots", files.size >= 19)
    }

    private fun renderAndSave(fileName: String, drawBlock: (Graphics2D) -> Unit) {
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        drawBlock(g)
        drawPreviewWatermark(g)
        g.dispose()
        val out = File(outputDir, fileName)
        ImageIO.write(img, "png", out)
    }

    private fun drawPreviewWatermark(g: Graphics2D) {
        g.font = fMono(10.5f, bold = true)
        g.color = Color(0x88, 0x88, 0x92, 165)
        val text = "WAKEMOTION UI PREVIEW"
        val tw = g.fontMetrics.stringWidth(text)
        g.drawString(text, (W - tw) / 2, H - 14)
    }

    private fun drawStatusBar(g: Graphics2D, dark: Boolean, timeText: String = "06:30") {
        val fg = if (dark) Color.WHITE else LightText
        g.font = fMono(13f, bold = true)
        g.color = fg
        g.drawString(timeText, 26, 32)
        // Signal + Wifi + Battery minimalist indicator
        g.fillRoundRect(W - 60, 21, 28, 12, 4, 4)
        g.color = if (dark) DarkBg else LightBg
        g.fillRoundRect(W - 58, 23, 21, 8, 2, 2)
        g.color = fg
        g.fillRect(W - 31, 24, 3, 6)
        // Halftone subtle corner dots like HalftoneCornerPattern
        g.color = if (dark) Color(245, 245, 245, 26) else Color(17, 17, 17, 18)
        for (row in 0..4) {
            for (col in 0..5) {
                if (row + col < 6) {
                    g.fillOval(W - 95 + col * 15, 16 + row * 15, 4, 4)
                }
            }
        }
    }

    private fun drawDotMatrix(
        g: Graphics2D,
        text: String,
        x: Int,
        yTop: Int,
        dotSize: Int,
        dotGap: Int,
        charGap: Int,
        color: Color,
        accentLastDot: Color? = null
    ) {
        var cx = x
        val upper = text.uppercase()
        upper.forEachIndexed { idx, ch ->
            val glyph = DOT_GLYPHS[ch] ?: DOT_GLYPHS[' ']!!
            val isLastDot = ch == '.' && idx == upper.lastIndex && accentLastDot != null
            g.color = if (isLastDot) accentLastDot else color
            for (r in glyph.indices) {
                for (c in glyph[r].indices) {
                    if (glyph[r][c] == '1') {
                        g.fillOval(cx + c * (dotSize + dotGap), yTop + r * (dotSize + dotGap), dotSize, dotSize)
                    }
                }
            }
            cx += glyph[0].length * (dotSize + dotGap) + charGap
        }
    }

    private fun drawCard(
        g: Graphics2D,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        bg: Color,
        border: Color? = null,
        radius: Int = 24
    ) {
        g.color = bg
        g.fill(RoundRectangle2D.Float(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), radius.toFloat(), radius.toFloat()))
        if (border != null) {
            g.color = border
            g.stroke = BasicStroke(1.5f)
            g.draw(RoundRectangle2D.Float(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), radius.toFloat(), radius.toFloat()))
        }
    }

    private fun drawPill(
        g: Graphics2D,
        text: String,
        x: Int,
        y: Int,
        bg: Color,
        fg: Color,
        fontSize: Float = 11.5f
    ): Int {
        g.font = fMono(fontSize, bold = true)
        val fm = g.fontMetrics
        val pw = fm.stringWidth(text) + 22
        val ph = 26
        g.color = bg
        g.fillRoundRect(x, y, pw, ph, ph, ph)
        g.color = fg
        g.drawString(text, x + 11, y + 17)
        return pw
    }

    private fun drawSwitch(g: Graphics2D, x: Int, y: Int, checked: Boolean) {
        g.color = if (checked) AccentRed else Color(0x55, 0x55, 0x60)
        g.fillRoundRect(x, y, 50, 28, 28, 28)
        g.color = Color.WHITE
        g.fillOval(if (checked) x + 24 else x + 4, y + 3, 22, 22)
    }

    private fun drawEmblem(g: Graphics2D, cx: Int, cy: Int, r: Int) {
        g.color = Color(0x16, 0x16, 0x1A)
        g.fillOval(cx - r, cy - r, r * 2, r * 2)
        for (i in 0 until 12) {
            val angle = -PI / 2.0 + i * (2.0 * PI / 12.0)
            val dx = (cx + cos(angle) * (r * 0.72)).toInt()
            val dy = (cy + sin(angle) * (r * 0.72)).toInt()
            g.color = if (i == 0) AccentRed else Color.WHITE
            g.fillOval(dx - 2, dy - 2, 4, 4)
        }
        g.color = Color.WHITE
        g.font = fMono((r * 0.65f), bold = true)
        g.drawString(">>", cx - (r * 0.42).toInt(), cy + (r * 0.25).toInt())
    }

    private fun drawNavBar(g: Graphics2D, dark: Boolean, activeIdx: Int) {
        val bg = if (dark) DarkCard else LightCard
        val border = if (dark) DarkBorder else LightBorder
        val textSec = if (dark) DarkTextSec else LightTextSec
        drawCard(g, 24, H - 102, W - 48, 66, bg, border, radius = 33)
        val labels = listOf("Home", "Alarms", "Notes", "Stats")
        val step = (W - 72) / 4
        labels.forEachIndexed { idx, label ->
            val cx = 36 + idx * step + step / 2
            val isActive = idx == activeIdx
            if (isActive) {
                g.color = AccentRedSoft
                g.fillRoundRect(cx - 42, H - 90, 84, 42, 22, 22)
            }
            g.font = fInter(13f, bold = isActive)
            g.color = if (isActive) AccentRed else textSec
            val tw = g.fontMetrics.stringWidth(label)
            g.drawString(label, cx - tw / 2, H - 64)
        }
    }

    private fun drawBackHeader(g: Graphics2D, dark: Boolean, title: String, dotTitle: String? = null) {
        val fg = if (dark) DarkText else LightText
        g.color = fg
        g.font = fInter(24f, bold = true)
        g.drawString("<", 28, 92)
        if (dotTitle != null) {
            drawDotMatrix(g, dotTitle, 64, 70, 3, 2, 5, fg, AccentRed)
        } else {
            g.font = fInter(24f, bold = true)
            g.drawString(title, 62, 92)
        }
    }

    private fun drawWrapped(g: Graphics2D, text: String, x: Int, y: Int, maxW: Int, lineH: Int): Int {
        val fm = g.fontMetrics
        var cy = y
        val words = text.split(" ")
        var line = StringBuilder()
        for (w in words) {
            val test = if (line.isEmpty()) w else "$line $w"
            if (fm.stringWidth(test) > maxW && line.isNotEmpty()) {
                g.drawString(line.toString(), x, cy)
                cy += lineH
                line = StringBuilder(w)
            } else {
                line = StringBuilder(test)
            }
        }
        if (line.isNotEmpty()) {
            g.drawString(line.toString(), x, cy)
            cy += lineH
        }
        return cy
    }

    // --- Screen 1: Onboarding ---
    private fun drawOnboarding(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)

        drawDotMatrix(g, "WAKE", 28, 128, 7, 3, 8, LightText)
        drawDotMatrix(g, "MOTION.", 28, 212, 7, 3, 8, LightText, AccentRed)

        g.font = fInter(22f, bold = true)
        g.color = LightText
        g.drawString("The alarm that gets you moving.", 28, 326)

        val rows = listOf(
            "Multi-Sensor Motion Verification" to "Run, jump, squat, walk, or climb stairs verified by real device sensors.",
            "Built for Morning Reliability" to "Exact alarm scheduling, lock-screen takeover, and automatic reboot recovery.",
            "100% Offline & Private" to "No accounts, no cloud tracking, and an emergency dismiss always within reach."
        )
        var y = 372
        rows.forEach { (title, desc) ->
            drawCard(g, 28, y, W - 56, 134, LightCard, LightBorder, 24)
            g.color = AccentRedSoft
            g.fillRoundRect(48, y + 26, 42, 42, 14, 14)
            g.color = AccentRed
            g.fillOval(63, y + 41, 12, 12)
            g.font = fInter(17f, bold = true)
            g.color = LightText
            g.drawString(title, 106, y + 46)
            g.font = fInter(13.5f)
            g.color = LightTextSec
            drawWrapped(g, desc, 106, y + 72, W - 160, 20)
            y += 150
        }

        // Buttons
        drawCard(g, 28, H - 196, W - 56, 60, HeroDark, radius = 20)
        g.font = fInter(17f, bold = true)
        g.color = Color.WHITE
        g.drawString("Get Started  ->", (W - g.fontMetrics.stringWidth("Get Started  ->")) / 2, H - 160)

        drawCard(g, 28, H - 122, W - 56, 54, LightCardSec, LightBorder, radius = 18)
        g.font = fInter(15.5f, bold = true)
        g.color = LightText
        g.drawString("Try a Movement Challenge", (W - g.fontMetrics.stringWidth("Try a Movement Challenge")) / 2, H - 89)
    }

    // --- Screen 2: Permission Setup ---
    private fun drawPermissions(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)

        g.font = fInter(25f, bold = true)
        g.color = LightText
        g.drawString("Alarm Readiness Setup", 26, 94)
        g.font = fMono(12.5f, bold = true)
        g.color = AccentRed
        g.drawString("6 of 6 required permissions configured", 26, 120)

        // Progress bar
        g.color = LightCardSec
        g.fillRoundRect(26, 136, W - 52, 8, 8, 8)
        g.color = AccentRed
        g.fillRoundRect(26, 136, W - 52, 8, 8, 8)

        val perms = listOf(
            Triple("Exact Alarm Scheduling", "Fires at exact scheduled second during Doze", "GRANTED"),
            Triple("Notifications", "Displays active alarm & reminder controls", "GRANTED"),
            Triple("Full-Screen Alarm Access", "Shows AMOLED interface over lock screen", "GRANTED"),
            Triple("Physical Activity Recognition", "Hardware step counter for Walk, Run, Stairs", "GRANTED"),
            Triple("Battery & Background Access", "Prevents Doze from delaying playback", "GRANTED"),
            Triple("Do Not Disturb Access", "Allows Bypass-DND alarms to sound", "GRANTED")
        )
        var y = 166
        perms.forEach { (title, sub, status) ->
            drawCard(g, 24, y, W - 48, 108, LightCard, LightBorder, 22)
            g.font = fInter(16f, bold = true)
            g.color = LightText
            g.drawString(title, 44, y + 36)
            drawPill(g, status, W - 134, y + 18, SuccessGreenSoft, SuccessGreen, 10.5f)
            g.font = fInter(13f)
            g.color = LightTextSec
            drawWrapped(g, sub, 44, y + 66, W - 96, 18)
            y += 120
        }

        drawCard(g, 24, y + 8, W - 48, 186, HeroDark, radius = 24)
        g.font = fMono(12f, bold = true)
        g.color = AccentRed
        g.drawString("VERIFY ALARM RELIABILITY", 46, y + 40)
        g.font = fInter(14f)
        g.color = Color(0xD0, 0xD0, 0xD6)
        drawWrapped(g, "Run a live Test Alarm to verify sound, vibration, lock-screen display, and sensor detection.", 46, y + 68, W - 96, 20)
        drawCard(g, 46, y + 122, W - 92, 48, AccentRed, radius = 14)
        g.font = fInter(15.5f, bold = true)
        g.color = Color.WHITE
        g.drawString("Run Live Test Alarm", (W - g.fontMetrics.stringWidth("Run Live Test Alarm")) / 2, y + 152)
    }

    // --- Screens 3 & 4: Home Dashboard Light / Dark ---
    private fun drawDashboard(g: Graphics2D, dark: Boolean) {
        val bg = if (dark) DarkBg else LightBg
        val card = if (dark) DarkCard else LightCard
        val border = if (dark) DarkBorder else LightBorder
        val textPrimary = if (dark) DarkText else LightText
        val textSec = if (dark) DarkTextSec else LightTextSec

        g.color = bg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark)

        // Header
        drawEmblem(g, 42, 82, 18)
        g.font = fInter(26f, bold = true)
        g.color = textPrimary
        g.drawString("WakeMotion", 70, 92)
        g.font = fMono(14f, bold = true)
        g.color = textSec
        g.drawString("SET", W - 56, 89)
        g.font = fInter(14.5f)
        g.drawString("Good morning, Early Riser", 26, 124)

        // Hero Next Alarm Card
        drawCard(g, 24, 146, W - 48, 224, HeroDark, DarkBorder, 28)
        g.font = fMono(12f, bold = true)
        g.color = AccentRed
        g.drawString("NEXT ALARM · IN 7H 14M", 46, 182)
        drawSwitch(g, W - 98, 162, checked = true)

        drawDotMatrix(g, "06:30", 46, 204, 6, 3, 7, Color.WHITE)
        g.font = fInter(18f, bold = true)
        g.color = Color.WHITE
        g.drawString("Morning Workout Alarm", 46, 304)
        drawPill(g, "SQUAT · 10 REPS", 46, 322, AccentRedSoft, AccentRed, 11f)
        drawPill(g, "STRICT", 214, 322, Color(0x26, 0x26, 0x2C), Color(0xD8, 0xD8, 0xE0), 11f)

        // Row 1
        val bw = (W - 62) / 2
        drawCard(g, 24, 386, bw, 134, card, border, 24)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("Reminders & Alarms", 42, 466)
        g.font = fInter(24f, bold = true)
        g.color = textPrimary
        g.drawString("4 active", 42, 498)
        g.color = textPrimary
        g.fillOval(42, 410, 22, 22)

        drawCard(g, 38 + bw, 386, bw, 134, card, border, 24)
        g.color = AccentRed
        g.fillOval(56 + bw, 410, 22, 22)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("Wake-up Streak", 56 + bw, 466)
        g.font = fInter(26f, bold = true)
        g.color = textPrimary
        g.drawString("7 days", 56 + bw, 498)

        // Row 2
        drawCard(g, 24, 534, bw, 128, card, border, 24)
        g.font = fInter(17f, bold = true)
        g.color = textPrimary
        g.drawString("Notes & Lists", 42, 614)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("6 saved", 42, 640)

        drawCard(g, 38 + bw, 534, bw, 128, card, border, 24)
        g.font = fInter(17f, bold = true)
        g.color = textPrimary
        g.drawString("Alarm History", 56 + bw, 614)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("28 events", 56 + bw, 640)

        // Row 3
        drawCard(g, 24, 676, bw, 126, card, border, 24)
        g.font = fInter(17f, bold = true)
        g.color = textPrimary
        g.drawString("Activity Stats", 42, 756)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("24 completed", 42, 782)

        drawCard(g, 38 + bw, 676, bw, 126, card, border, 24)
        g.font = fInter(17f, bold = true)
        g.color = textPrimary
        g.drawString("Challenges", 56 + bw, 756)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("6 sensors + calibrate", 56 + bw, 782)

        // Row 4
        drawCard(g, 24, 816, bw, 118, card, border, 24)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("Weekly Success", 42, 886)
        g.font = fInter(22f, bold = true)
        g.color = AccentRed
        g.drawString("92%", 42, 916)

        drawCard(g, 38 + bw, 816, bw, 118, card, border, 24)
        g.font = fInter(14f)
        g.color = textSec
        g.drawString("Avg. Dismiss", 56 + bw, 886)
        g.font = fInter(22f, bold = true)
        g.color = textPrimary
        g.drawString("24s", 56 + bw, 916)

        // FAB
        g.color = AccentRed
        g.fillOval(W - 88, H - 182, 58, 58)
        g.color = Color.WHITE
        g.font = fInter(30f, bold = true)
        g.drawString("+", W - 68, H - 143)

        drawNavBar(g, dark, 0)
    }

    // --- Screen 5: Alarms List ---
    private fun drawAlarmsList(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "", dotTitle = null)
        drawDotMatrix(g, "REMINDERS.", 62, 71, 2, 2, 3, LightText, AccentRed)

        // Clean top-right vector action icons (Search, Calendar, History)
        g.color = LightText
        g.stroke = BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        // Search icon
        g.drawOval(W - 128, 74, 15, 15)
        g.drawLine(W - 115, 87, W - 110, 92)
        // Calendar icon
        g.drawRoundRect(W - 88, 74, 17, 16, 4, 4)
        g.drawLine(W - 88, 80, W - 71, 80)
        // History icon
        g.drawOval(W - 48, 74, 17, 17)
        g.drawLine(W - 40, 78, W - 40, 83)
        g.drawLine(W - 40, 83, W - 35, 85)

        // Filter chips
        var cx = 24
        listOf("All" to true, "Wake-Up" to false, "Work" to false, "Health" to false).forEach { (lbl, sel) ->
            cx += drawPill(g, lbl, cx, 128, if (sel) AccentRed else LightCard, if (sel) Color.WHITE else LightText, 12f) + 10
        }

        g.font = fMono(12f, bold = true)
        g.color = AccentRed
        g.drawString("NEXT ALARM", 26, 184)

        val alarms = listOf(
            Triple("06:30", "Morning Workout Alarm", "Weekdays · Squat 10 reps · Strict"),
            Triple("07:15", "Drink Water & Stretch", "Daily · Walk 50 steps · Check-in"),
            Triple("09:00", "Deep Work Focus Block", "Weekdays · Math Puzzle"),
            Triple("22:30", "Wind Down & Journal", "Every day · Hold 3s")
        )
        var y = 198
        alarms.forEachIndexed { idx, (time, label, meta) ->
            if (idx == 1) {
                g.font = fMono(12f, bold = true)
                g.color = LightTextSec
                g.drawString("RECURRING", 26, y + 18)
                y += 32
            }
            drawCard(g, 24, y, W - 48, 124, LightCard, if (idx == 0) AccentRed else LightBorder, 24)
            drawDotMatrix(g, time, 44, y + 22, 4, 2, 5, LightText)
            drawSwitch(g, W - 98, y + 22, checked = idx < 3)
            g.font = fInter(17f, bold = true)
            g.color = LightText
            g.drawString(label, 44, y + 84)
            g.font = fInter(13f)
            g.color = LightTextSec
            g.drawString(meta, 44, y + 107)
            y += 138
        }

        // Bottom balanced Timer & New Alarm buttons
        val btnW = (W - 60) / 2
        drawCard(g, 24, H - 176, btnW, 54, LightCard, LightBorder, 18)
        g.font = fInter(16f, bold = true)
        g.color = LightText
        g.drawString("Timer", 24 + (btnW - g.fontMetrics.stringWidth("Timer")) / 2, H - 143)

        drawCard(g, 36 + btnW, H - 176, btnW, 54, AccentRed, radius = 18)
        g.color = Color.WHITE
        g.drawString("+ New Alarm", 36 + btnW + (btnW - g.fontMetrics.stringWidth("+ New Alarm")) / 2, H - 143)

        drawNavBar(g, false, 1)
    }

    // --- Screen 6: Alarm Editor & Scrolling Time Wheel ---
    private fun drawAlarmEditor(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "Edit Alarm")
        drawPill(g, "SAVE", W - 96, 72, AccentRed, Color.WHITE, 12f)

        // Wheel Time Picker Card
        drawCard(g, 24, 122, W - 48, 224, HeroDark, radius = 26)
        g.color = Color(0x26, 0x26, 0x2C)
        g.fillRoundRect(46, 206, W - 92, 56, 16, 16)

        val cols = listOf(listOf("05", "06", "07"), listOf("29", "30", "31"), listOf("AM", "PM", ""))
        val xs = listOf(130, 265, 395)
        cols.forEachIndexed { ci, items ->
            items.forEachIndexed { ri, txt ->
                val isCenter = (ci < 2 && ri == 1) || (ci == 2 && ri == 0)
                g.font = fMono(if (isCenter) 34f else 22f, bold = isCenter)
                g.color = if (isCenter) Color.WHITE else Color(0x70, 0x70, 0x7B)
                val py = if (ci == 2) (if (ri == 0) 244 else 290) else (182 + ri * 62)
                g.drawString(txt, xs[ci], py)
            }
        }

        // Form Cards
        drawCard(g, 24, 364, W - 48, 92, LightCard, LightBorder, 22)
        g.font = fMono(11.5f, bold = true)
        g.color = LightTextSec
        g.drawString("LABEL", 44, 392)
        g.font = fInter(18f, bold = true)
        g.color = LightText
        g.drawString("Morning Workout Alarm", 44, 424)

        drawCard(g, 24, 472, W - 48, 128, LightCard, LightBorder, 22)
        g.font = fMono(11.5f, bold = true)
        g.color = LightTextSec
        g.drawString("RECURRENCE", 44, 500)
        var rx = 44
        listOf("Once" to false, "Weekdays" to true, "Daily" to false, "Custom" to false).forEach { (l, s) ->
            rx += drawPill(g, l, rx, 520, if (s) AccentRed else LightCardSec, if (s) Color.WHITE else LightText, 12f) + 8
        }

        drawCard(g, 24, 616, W - 48, 186, LightCard, LightBorder, 22)
        g.font = fMono(11.5f, bold = true)
        g.color = LightTextSec
        g.drawString("DISMISSAL CHALLENGE & DIFFICULTY", 44, 646)
        var cx = 44
        listOf("Squat" to true, "Run" to false, "Jump" to false, "Stairs" to false).forEach { (l, s) ->
            cx += drawPill(g, l, cx, 666, if (s) AccentRed else LightCardSec, if (s) Color.WHITE else LightText, 12f) + 8
        }
        cx = 44
        listOf("Easy (5)" to false, "Medium (10)" to true, "Hard (15)" to false).forEach { (l, s) ->
            cx += drawPill(g, l, cx, 712, if (s) HeroDark else LightCardSec, if (s) Color.WHITE else LightText, 11.5f) + 8
        }

        drawCard(g, 24, 818, W - 48, 220, LightCard, LightBorder, 22)
        g.font = fMono(11.5f, bold = true)
        g.color = LightTextSec
        g.drawString("SOUND, STRICT MODE & VERIFICATION", 44, 848)
        listOf(
            "Ringtone: Digital Pulse (90% · Fade-in)" to true,
            "Strict Mode (Lock settings while active)" to true,
            "Wake-Up Verification (3m check-in)" to true,
            "Bypass Do Not Disturb (if permitted)" to false
        ).forEachIndexed { idx, (lbl, on) ->
            val ry = 876 + idx * 42
            g.font = fInter(14.5f)
            g.color = LightText
            g.drawString(lbl, 44, ry + 18)
            drawSwitch(g, W - 96, ry - 2, on)
        }
    }

    // --- Screen 7: Challenge Selection Grid ---
    private fun drawChallengeSelection(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "Challenges")

        val cards = listOf(
            Triple("Run", "10–60 sec stride cadence", "READY"),
            Triple("Shake", "15–100 firm axis reversals", "READY"),
            Triple("Jump", "5–25 takeoff & landing", "READY"),
            Triple("Squat", "5–20 full 5-phase reps", "CALIBRATED"),
            Triple("Walk", "20–200 verified steps", "READY"),
            Triple("Stairs", "Barometer elevation check", "READY"),
            Triple("Random", "Approved challenge pool", "ACTIVE"),
            Triple("Combined", "Multi-step sequence", "ACTIVE")
        )
        val cw = (W - 62) / 2
        cards.forEachIndexed { idx, (name, desc, badge) ->
            val col = idx % 2
            val row = idx / 2
            val x = 24 + col * (cw + 14)
            val y = 128 + row * 198
            val highlight = name == "Squat"
            drawCard(g, x, y, cw, 182, if (highlight) HeroDark else LightCard, if (highlight) AccentRed else LightBorder, 24)
            drawPill(g, badge, x + 16, y + 18, if (highlight) AccentRedSoft else SuccessGreenSoft, if (highlight) AccentRed else SuccessGreen, 10f)
            g.font = fInter(20f, bold = true)
            g.color = if (highlight) Color.WHITE else LightText
            g.drawString(name, x + 16, y + 86)
            g.font = fInter(13f)
            g.color = if (highlight) DarkTextSec else LightTextSec
            drawWrapped(g, desc, x + 16, y + 114, cw - 32, 18)
            g.font = fMono(11.5f, bold = true)
            g.color = if (highlight) Color.WHITE else AccentRed
            g.drawString("PRACTICE / CALIBRATE ->", x + 16, y + 162)
        }
    }

    // --- Screens 8–12: Active Alarm AMOLED & Physical Challenges ---
    private fun drawActiveAlarmAmoled(
        g: Graphics2D,
        challenge: String?,
        progress: Int,
        total: Int,
        phase: String,
        conf: Int
    ) {
        g.color = AmoledBlack
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = true)

        // Top active badge + pills
        g.color = AccentRed
        g.fillOval(26, 74, 10, 10)
        g.font = fMono(12.5f, bold = true)
        g.drawString("ALARM ACTIVE", 44, 84)
        drawPill(g, "WAKE-UP", W - 208, 66, DarkCard, Color.WHITE, 10.5f)
        drawPill(g, "HIGH", W - 110, 66, AccentRedSoft, AccentRed, 10.5f)

        drawDotMatrix(g, "06:30", 26, 114, 6, 3, 8, Color.WHITE)
        g.font = fMono(12.5f)
        g.color = DarkTextSec
        g.drawString("TUESDAY, DEC 8", 26, 198)

        g.font = fInter(24f, bold = true)
        g.color = Color.WHITE
        g.drawString("Morning Workout Alarm", 26, 238)

        val activeName = challenge ?: "SQUAT"
        val cur = if (challenge == null) 0 else progress
        val tgt = if (challenge == null) 10 else total
        val ratio = if (tgt > 0) cur.toFloat() / tgt.toFloat() else 0f

        // Center Challenge Panel & Segmented Ring
        drawCard(g, 24, 266, W - 48, 424, Color(0x11, 0x11, 0x14), DarkBorder, 28)
        drawPill(g, "$activeName CHALLENGE", (W - 180) / 2, 286, AccentRedSoft, AccentRed, 11.5f)

        val ringCx = W / 2
        val ringCy = 434
        val ringR = 96
        val segs = 24
        for (i in 0 until segs) {
            val angle = -90.0 + i * (360.0 / segs)
            val filled = i < (ratio * segs).toInt()
            g.color = if (filled) AccentRed else Color(0x2A, 0x2A, 0x32)
            g.stroke = BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(
                Arc2D.Double(
                    (ringCx - ringR).toDouble(),
                    (ringCy - ringR).toDouble(),
                    (ringR * 2).toDouble(),
                    (ringR * 2).toDouble(),
                    -angle,
                    -(360.0 / segs - 5.0),
                    Arc2D.OPEN
                )
            )
        }
        g.font = fMono(42f, bold = true)
        g.color = Color.WHITE
        val countStr = "$cur / $tgt"
        g.drawString(countStr, ringCx - g.fontMetrics.stringWidth(countStr) / 2, ringCy + 14)

        g.font = fMono(12f, bold = true)
        g.color = if (challenge == null) DarkTextSec else SuccessGreen
        val statusLabel = if (challenge == null) "HOLD PHONE AT CHEST OR POCKET" else "$phase · $conf%"
        g.drawString(statusLabel, (W - g.fontMetrics.stringWidth(statusLabel)) / 2, 570)

        // Simulated waveform bar visualizer
        val waveX = 58
        val waveY = 636
        for (i in 0 until 26) {
            val amp = ((sin(i * 0.7 + cur) * 0.5 + 0.5) * 34).toInt().coerceAtLeast(8)
            g.color = if (i % 3 == 0) AccentRed else Color(0x45, 0x45, 0x52)
            g.fillRoundRect(waveX + i * 16, waveY - amp / 2, 8, amp, 4, 4)
        }

        // Bottom Separated Controls
        drawCard(g, 24, 712, W - 48, 52, DarkCard, DarkBorder, 18)
        g.font = fInter(15.5f, bold = true)
        g.color = Color.WHITE
        g.drawString("Snooze 5m (2 left)", (W - g.fontMetrics.stringWidth("Snooze 5m (2 left)")) / 2, 744)

        val half = (W - 58) / 2
        drawCard(g, 24, 776, half, 50, Color(0x12, 0x12, 0x15), DarkBorder, 16)
        g.font = fInter(14.5f, bold = true)
        g.color = Color.WHITE
        g.drawString("Silence 30s", 24 + (half - g.fontMetrics.stringWidth("Silence 30s")) / 2, 807)

        drawCard(g, 34 + half, 776, half, 50, Color(0x12, 0x12, 0x15), DarkBorder, 16)
        g.color = Color(0x7C, 0xB7, 0xFF)
        g.drawString("Switch Puzzle", 34 + half + (half - g.fontMetrics.stringWidth("Switch Puzzle")) / 2, 807)

        drawCard(g, 24, 838, W - 48, 50, Color(0x15, 0x12, 0x0D), Color(0x3A, 0x2E, 0x20), 16)
        g.font = fInter(14.5f, bold = true)
        g.color = Color(0xFF, 0xD1, 0x80)
        g.drawString("Bypass Challenge (15s Hold + Puzzle)", (W - g.fontMetrics.stringWidth("Bypass Challenge (15s Hold + Puzzle)")) / 2, 869)

        drawCard(g, 24, 900, W - 48, 50, Color(0x13, 0x0B, 0x0C), Color(0x3E, 0x1C, 0x1E), 16)
        g.color = Color(0xFF, 0x8A, 0x80)
        g.drawString("Genuine Emergency Stop", (W - g.fontMetrics.stringWidth("Genuine Emergency Stop")) / 2, 931)
    }

    // --- Screen 13: Cognitive Challenge ---
    private fun drawCognitiveChallenge(g: Graphics2D) {
        g.color = AmoledBlack
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = true)

        drawPill(g, "ACCESSIBLE SWITCH · FROM SQUAT", 26, 72, InfoBlueSoft, Color(0x7C, 0xB7, 0xFF), 11f)
        drawDotMatrix(g, "06:31", 26, 118, 6, 3, 8, Color.WHITE)
        g.font = fInter(22f, bold = true)
        g.color = Color.WHITE
        g.drawString("Morning Workout Alarm", 26, 206)

        drawCard(g, 24, 246, W - 48, 430, DarkCard, DarkBorder, 28)
        g.font = fMono(12f, bold = true)
        g.color = AccentRed
        g.drawString("COGNITIVE DISMISSAL · MATH QUESTION", 46, 288)
        g.font = fMono(38f, bold = true)
        g.color = Color.WHITE
        g.drawString("27 + 18 - 9 = ?", 46, 356)

        drawCard(g, 46, 392, W - 92, 64, AmoledBlack, InfoBlue, 16)
        g.font = fMono(26f, bold = true)
        g.color = Color.WHITE
        g.drawString("36", 66, 434)

        drawCard(g, 46, 480, W - 92, 58, AccentRed, radius = 18)
        g.font = fInter(17f, bold = true)
        g.color = Color.WHITE
        g.drawString("Verify & Dismiss", (W - g.fontMetrics.stringWidth("Verify & Dismiss")) / 2, 516)

        g.font = fInter(13.5f)
        g.color = DarkTextSec
        drawWrapped(g, "Logged as Challenge Switched (Squat -> Math) for accurate wake-up tracking.", 46, 574, W - 92, 20)
    }

    // --- Screen 14: Challenge Complete Summary ---
    private fun drawChallengeComplete(g: Graphics2D) {
        g.color = AmoledBlack
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = true)

        drawCard(g, 24, 240, W - 48, 520, HeroDark, DarkBorder, 30)
        g.color = SuccessGreenSoft
        g.fillOval(W / 2 - 42, 290, 84, 84)
        g.color = SuccessGreen
        g.stroke = BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.drawLine(W / 2 - 16, 333, W / 2 - 4, 345)
        g.drawLine(W / 2 - 4, 345, W / 2 + 18, 321)

        g.font = fMono(12.5f, bold = true)
        g.color = SuccessGreen
        val tag = "CHALLENGE VERIFIED"
        g.drawString(tag, (W - g.fontMetrics.stringWidth(tag)) / 2, 412)

        g.font = fInter(28f, bold = true)
        g.color = Color.WHITE
        val h1 = "Good Morning!"
        g.drawString(h1, (W - g.fontMetrics.stringWidth(h1)) / 2, 456)

        g.font = fInter(16f)
        g.color = DarkTextSec
        val sub = "10 / 10 Squats verified in 24s"
        g.drawString(sub, (W - g.fontMetrics.stringWidth(sub)) / 2, 492)

        drawPill(g, "8-DAY STREAK ACTIVE", (W - 196) / 2, 522, AccentRedSoft, AccentRed, 12f)

        drawCard(g, 52, 650, W - 104, 58, AccentRed, radius = 18)
        g.font = fInter(17f, bold = true)
        g.color = Color.WHITE
        g.drawString("Finish & Start Day", (W - g.fontMetrics.stringWidth("Finish & Start Day")) / 2, 686)
    }

    // --- Screen 15: Emergency Dismissal & Bypass Separation ---
    private fun drawEmergencyDismiss(g: Graphics2D) {
        drawActiveAlarmAmoled(g, "SQUAT", 2, 10, "ASCENDING", 76)
        g.color = Color(0, 0, 0, 190)
        g.fillRect(0, 0, W, H)

        drawCard(g, 28, 220, W - 56, 620, DarkCardElev, DarkBorder, 28)
        g.font = fMono(12f, bold = true)
        g.color = WarningAmber
        g.drawString("BYPASS PROTECTION VS. EMERGENCY SAFETY", 52, 260)

        // Ordinary Bypass Section
        drawCard(g, 48, 282, W - 96, 224, Color(0x16, 0x13, 0x0E), Color(0x4A, 0x39, 0x20), 22)
        g.font = fInter(17f, bold = true)
        g.color = Color(0xFF, 0xD1, 0x80)
        g.drawString("Ordinary Bypass (15s Continuous Hold)", 68, 316)
        g.font = fInter(13.5f)
        g.color = DarkTextSec
        drawWrapped(g, "Hold continuously for 15 seconds (releasing resets progress), then solve a 3-term math verification.", 68, 344, W - 136, 19)
        g.color = Color(0x2D, 0x28, 0x20)
        g.fillRoundRect(68, 412, W - 136, 10, 10, 10)
        g.color = WarningAmber
        g.fillRoundRect(68, 412, (W - 136) * 6 / 10, 10, 10, 10)
        g.font = fMono(12f, bold = true)
        g.drawString("HOLDING... 9.0S / 15.0S", 68, 446)
        g.font = fInter(13f)
        g.color = Color.WHITE
        g.drawString("[x] Schedule 3-minute wake-up check", 68, 480)

        // Genuine Emergency Section
        drawCard(g, 48, 524, W - 96, 228, Color(0x1A, 0x0D, 0x0E), AccentRed, 22)
        g.font = fInter(17f, bold = true)
        g.color = Color.WHITE
        g.drawString("Genuine Emergency Stop", 68, 558)
        g.font = fInter(13.5f)
        g.color = Color(0xD8, 0xD8, 0xE0)
        drawWrapped(g, "For urgent safety, injury, or hardware failure. Stops immediately with zero delay, does not auto-restart, and is excluded from streaks.", 68, 586, W - 136, 19)
        drawCard(g, 68, 676, W - 136, 52, AccentRed, radius = 16)
        g.font = fInter(16f, bold = true)
        g.color = Color.WHITE
        g.drawString("Stop Immediately", (W - g.fontMetrics.stringWidth("Stop Immediately")) / 2, 708)

        g.font = fInter(15f, bold = true)
        g.color = DarkTextSec
        g.drawString("Return to Challenge", (W - g.fontMetrics.stringWidth("Return to Challenge")) / 2, 804)
    }

    // --- Screen 16: Wake-Up Verification ---
    private fun drawWakeVerification(g: Graphics2D) {
        g.color = HeroDark
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = true)

        g.color = AccentRedSoft
        g.fillOval(W / 2 - 44, 340, 88, 88)
        g.color = AccentRed
        g.stroke = BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.drawLine(W / 2 - 16, 385, W / 2 - 4, 397)
        g.drawLine(W / 2 - 4, 397, W / 2 + 18, 373)

        g.font = fMono(13f, bold = true)
        g.color = AccentRed
        val t1 = "WAKE-UP VERIFICATION"
        g.drawString(t1, (W - g.fontMetrics.stringWidth(t1)) / 2, 472)

        g.font = fInter(28f, bold = true)
        g.color = Color.WHITE
        val t2 = "Are you still awake?"
        g.drawString(t2, (W - g.fontMetrics.stringWidth(t2)) / 2, 518)

        g.font = fInter(16f)
        g.color = Color(0xC8, 0xC8, 0xD0)
        val t3 = "Tap confirm within 24s or a follow-up alarm triggers."
        g.drawString(t3, (W - g.fontMetrics.stringWidth(t3)) / 2, 558)

        drawCard(g, 36, 616, W - 72, 60, AccentRed, radius = 20)
        g.font = fInter(18f, bold = true)
        g.color = Color.WHITE
        g.drawString("I Am Awake", (W - g.fontMetrics.stringWidth("I Am Awake")) / 2, 653)
    }

    // --- Screen 17: Notes & Checklists ---
    private fun drawNotesList(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "Notes", dotTitle = "NOTES.")

        var cx = 24
        listOf("Notes" to true, "Pinned" to false, "Folders" to false, "Tags" to false, "Archive" to false).forEach { (l, s) ->
            cx += drawPill(g, l, cx, 128, if (s) HeroDark else LightCard, if (s) Color.WHITE else LightText, 12f) + 8
        }

        val cw = (W - 62) / 2
        // Note 1 (Pinned Checklist)
        drawCard(g, 24, 180, cw, 248, LightCard, LightBorder, 24)
        drawPill(g, "PINNED", 40, 198, AccentRedSoft, AccentRed, 10f)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Morning Routine", 40, 250)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        g.drawString("[x] Drink 500ml water", 40, 282)
        g.drawString("[x] Open blinds", 40, 306)
        g.drawString("[ ] 10m mobility stretch", 40, 330)
        drawPill(g, "ALARM 06:30", 40, 384, Color(0xEE, 0xEE, 0xF3), LightText, 10f)

        // Note 2 (Locked Private Note)
        drawCard(g, 38 + cw, 180, cw, 210, Color(0xE6, 0xEA, 0xF0), LightBorder, 24)
        drawPill(g, "PIN LOCKED", 54 + cw, 198, HeroDark, Color.WHITE, 10f)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Personal Journal", 54 + cw, 250)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        drawWrapped(g, "Content hidden on lock screen & widgets. Tap to unlock with PIN.", 54 + cw, 282, cw - 32, 19)

        // Note 3
        drawCard(g, 24, 444, cw, 180, Color(0xF0, 0xEB, 0xE2), LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Grocery List", 40, 480)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        g.drawString("Oats, espresso beans,", 40, 510)
        g.drawString("Greek yogurt, berries", 40, 532)

        // Note 4
        drawCard(g, 38 + cw, 406, cw, 200, LightCard, LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Training Split", 54 + cw, 442)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        drawWrapped(g, "Mon/Wed/Fri: Lower & squats. Tue/Thu: Zone 2 run.", 54 + cw, 472, cw - 32, 19)

        drawNavBar(g, false, 2)
    }

    // --- Screen 18: History & Statistics ---
    private fun drawStatsAndHistory(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "Stats", dotTitle = "PROGRESS.")

        var px = 24
        listOf("Week" to true, "Month" to false, "All Time" to false).forEach { (l, s) ->
            px += drawPill(g, l, px, 128, if (s) AccentRed else LightCard, if (s) Color.WHITE else LightText, 12f) + 10
        }

        // Streak Hero
        drawCard(g, 24, 174, W - 48, 86, LightCard, LightBorder, 24)
        g.font = fInter(21f, bold = true)
        g.color = LightText
        g.drawString("7-day streak", 46, 210)
        g.font = fInter(14f)
        g.color = LightTextSec
        g.drawString("Keep it up! Longest: 14 days", 46, 236)

        // 2-Col Metrics
        val bw = (W - 62) / 2
        drawCard(g, 24, 274, bw, 108, LightCard, LightBorder, 24)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        g.drawString("Weekly success", 42, 314)
        g.font = fInter(28f, bold = true)
        g.color = SuccessGreen
        g.drawString("92%", 42, 354)

        drawCard(g, 38 + bw, 274, bw, 108, LightCard, LightBorder, 24)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        g.drawString("Bypass frequency", 56 + bw, 314)
        g.font = fInter(28f, bold = true)
        g.color = AccentRed
        g.drawString("4%", 56 + bw, 354)

        // Behavioral Insight Card
        drawCard(g, 24, 396, W - 48, 106, HeroDark, radius = 24)
        g.font = fMono(11.5f, bold = true)
        g.color = AccentRed
        g.drawString("BEHAVIORAL INSIGHT", 44, 428)
        g.font = fInter(13.5f)
        g.color = Color(0xE5, 0xE5, 0xEB)
        drawWrapped(g, "High reliability this week: 92% of active alarms completed via verified physical movement.", 44, 454, W - 88, 19)

        // Bar Chart
        drawCard(g, 24, 516, W - 48, 224, LightCard, LightBorder, 24)
        g.font = fInter(16f, bold = true)
        g.color = LightText
        g.drawString("Activity Consistency", 44, 550)
        val vals = listOf("M" to 80, "T" to 95, "W" to 60, "T" to 100, "F" to 90, "S" to 70, "S" to 85)
        vals.forEachIndexed { idx, (day, h) ->
            val bx = 56 + idx * 64
            g.color = AccentRed
            g.fillRoundRect(bx, 700 - h, 28, h, 10, 10)
            g.font = fMono(11.5f)
            g.color = LightTextSec
            g.drawString(day, bx + 9, 724)
        }

        // Outcome Breakdown
        drawCard(g, 24, 754, W - 48, 260, LightCard, LightBorder, 24)
        g.font = fInter(16f, bold = true)
        g.color = LightText
        g.drawString("Outcome Breakdown", 44, 788)
        val outcomes = listOf(
            "Challenge completions" to "24",
            "Challenge switches" to "2",
            "Ordinary bypasses" to "1",
            "Emergency dismissals" to "0",
            "Snoozed / Missed" to "3 / 0"
        )
        outcomes.forEachIndexed { idx, (k, v) ->
            val ry = 824 + idx * 36
            g.font = fInter(14.5f)
            g.color = LightTextSec
            g.drawString(k, 44, ry)
            g.font = fInter(15f, bold = true)
            g.color = LightText
            g.drawString(v, W - 44 - g.fontMetrics.stringWidth(v), ry)
        }

        drawNavBar(g, false, 3)
    }

    // --- Screen 19: Settings & Motion Controls ---
    private fun drawSettings(g: Graphics2D) {
        g.color = LightBg
        g.fillRect(0, 0, W, H)
        drawStatusBar(g, dark = false)
        drawBackHeader(g, dark = false, title = "Settings")

        // Appearance
        drawCard(g, 24, 122, W - 48, 170, LightCard, LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Appearance & Profile", 44, 158)
        var tx = 44
        listOf("System" to true, "Light" to false, "Dark" to false).forEach { (l, s) ->
            tx += drawPill(g, l, tx, 178, if (s) AccentRed else LightCardSec, if (s) Color.WHITE else LightText, 12f) + 8
        }
        g.font = fInter(15f)
        g.color = LightText
        g.drawString("24-hour clock format", 44, 256)
        drawSwitch(g, W - 96, 236, true)

        // Motion & Animations + Live Preview
        drawCard(g, 24, 308, W - 48, 258, LightCard, LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Motion & Animations", 44, 344)
        drawCard(g, 44, 366, W - 88, 76, HeroDark, radius = 18)
        g.font = fMono(11f, bold = true)
        g.color = AccentRed
        g.drawString("LIVE MOTION PREVIEW", 62, 394)
        g.font = fInter(14f)
        g.color = Color.WHITE
        g.drawString("Balanced · 100% intensity", 62, 422)
        drawPill(g, "Tap Test", W - 156, 390, AccentRed, Color.WHITE, 11.5f)
        var sx = 44
        listOf("Snappy" to false, "Balanced" to true, "Calm" to false).forEach { (l, s) ->
            sx += drawPill(g, l, sx, 462, if (s) AccentRed else LightCardSec, if (s) Color.WHITE else LightText, 12f) + 8
        }
        g.font = fInter(14.5f)
        g.color = LightText
        g.drawString("Screen, shared-element & haptic motion", 44, 534)
        drawSwitch(g, W - 96, 514, true)

        // Diagnostics & Strict Mode
        drawCard(g, 24, 582, W - 48, 236, LightCard, LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Reliability, Strict Mode & Sensors", 44, 618)
        listOf(
            "Permission Center (6/6 configured)",
            "Alarm Health & Delivery Diagnostics",
            "Sensor Diagnostic & Calibration Mode",
            "Default Strict Mode & Wake Verification"
        ).forEachIndexed { idx, row ->
            val ry = 656 + idx * 38
            g.font = fInter(14.5f)
            g.color = LightTextSec
            g.drawString(row, 44, ry)
            g.color = LightText
            g.drawString(">", W - 56, ry)
        }

        // Offline Privacy & Backup
        drawCard(g, 24, 834, W - 48, 236, LightCard, LightBorder, 24)
        g.font = fInter(17f, bold = true)
        g.color = LightText
        g.drawString("Privacy, PIN Lock & Offline Data", 44, 870)
        g.font = fInter(13.5f)
        g.color = LightTextSec
        drawWrapped(g, "All alarms, notes, checklists, custom ringtone links, and diagnostics stay 100% local on your device.", 44, 898, W - 88, 19)
        val bw = (W - 100) / 2
        drawCard(g, 44, 956, bw, 44, LightCardSec, LightBorder, 14)
        g.font = fInter(14f, bold = true)
        g.color = LightText
        g.drawString("Export JSON", 44 + (bw - g.fontMetrics.stringWidth("Export JSON")) / 2, 984)
        drawCard(g, 56 + bw, 956, bw, 44, LightCardSec, LightBorder, 14)
        g.color = LightText
        g.drawString("Import JSON", 56 + bw + (bw - g.fontMetrics.stringWidth("Import JSON")) / 2, 984)
        drawCard(g, 44, 1012, W - 88, 44, AccentRed, radius = 14)
        g.color = Color.WHITE
        g.drawString("Delete All Personal Data", (W - g.fontMetrics.stringWidth("Delete All Personal Data")) / 2, 1040)
    }
}
