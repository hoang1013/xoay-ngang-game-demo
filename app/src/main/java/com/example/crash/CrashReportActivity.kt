package com.example.crash

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.system.exitProcess

/**
 * Ultra-minimal crash black-box viewer running in the isolated `:crash_report` process.
 *
 * Uses strictly plain Android Views (`LinearLayout`, `ScrollView`, `TextView`, `Button`)
 * with ZERO Jetpack Compose dependencies and ZERO drawable/image/XML resource loading so
 * it can reliably display the exact stack trace even when the main process crashed during
 * startup, Compose initialization, or resource decoding.
 */
class CrashReportActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reportText = AppCrashHandler.readLastCrashReport(
            context = applicationContext ?: this,
            intentExtra = intent?.getStringExtra(AppCrashHandler.EXTRA_STACK_TRACE),
        )

        val padPx = dp(16)
        val gapPx = dp(12)
        val minTouchPx = dp(48)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(padPx, padPx, padPx, padPx)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            root.setOnApplyWindowInsetsListener { view, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val sys = insets.getInsets(
                        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                    )
                    view.setPadding(
                        padPx + sys.left,
                        padPx + sys.top,
                        padPx + sys.right,
                        padPx + sys.bottom,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(
                        padPx + insets.systemWindowInsetLeft,
                        padPx + insets.systemWindowInsetTop,
                        padPx + insets.systemWindowInsetRight,
                        padPx + insets.systemWindowInsetBottom,
                    )
                }
                insets
            }
        }

        val titleView = TextView(this).apply {
            text = "Cây Tri Thức — Báo lỗi đột ngột"
            setTextColor(Color.parseColor("#FF8A80"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(0, 0, 0, dp(4))
        }
        root.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = "Nhấn \"Copy lỗi\" và gửi đoạn nhật ký bên dưới để sửa chính xác nguyên nhân:"
            setTextColor(Color.parseColor("#CFD8DC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, 0, 0, gapPx)
        }
        root.addView(subtitleView)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }

        val traceTextView = TextView(this).apply {
            text = reportText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        scrollView.addView(traceTextView)
        root.addView(scrollView)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, gapPx, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val copyButton = Button(this).apply {
            text = "Copy lỗi"
            contentDescription = "Copy lỗi vào bộ nhớ tạm"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2E7D32"))
            minHeight = minTouchPx
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                val copied = runCatching {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("CayTriThucCrash", reportText))
                    clipboard != null
                }.getOrDefault(false)
                Toast.makeText(
                    this@CrashReportActivity,
                    if (copied) "Đã sao chép chi tiết lỗi" else "Không thể sao chép vào bộ nhớ tạm",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        buttonRow.addView(copyButton)

        val closeButton = Button(this).apply {
            text = "Đóng"
            contentDescription = "Đóng màn hình báo lỗi"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#B71C1C"))
            minHeight = minTouchPx
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(8)
            }
            setOnClickListener {
                finishAffinity()
                Process.killProcess(Process.myPid())
                exitProcess(0)
            }
        }
        buttonRow.addView(closeButton)

        root.addView(buttonRow)
        setContentView(root)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
}
