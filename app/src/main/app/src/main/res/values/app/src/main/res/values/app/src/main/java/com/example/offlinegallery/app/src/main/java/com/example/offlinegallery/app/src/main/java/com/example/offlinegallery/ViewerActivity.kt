package com.example.offlinegallery

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

class ViewerActivity : Activity() {

    private lateinit var iv: ImageView
    private lateinit var counter: TextView
    private var images = emptyList<android.net.Uri>()
    private var pos = 0
    private var scale = 1f
    private var loadToken = 0

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK

        iv = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        counter = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(24, 24, 24, 24)
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(iv, FrameLayout.LayoutParams(-1, -1))
            addView(counter, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        }
        setContentView(root)
        pos = intent.getIntExtra("pos", 0)

        val scaleDetector = ScaleGestureDetector(this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    scale = (scale * d.scaleFactor).coerceIn(1f, 6f)
                    iv.scaleX = scale; iv.scaleY = scale
                    if (scale <= 1f) { iv.translationX = 0f; iv.translationY = 0f }
                    return true
                }
            })

        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (scale <= 1.05f && abs(vx) > abs(vy) && abs(vx) > 800f) {
                    go(if (vx < 0) 1 else -1)
                    return true
                }
                return false
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (scale > 1.05f && !scaleDetector.isInProgress) {
                    iv.translationX -= dx
                    iv.translationY -= dy
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                scale = if (scale > 1.05f) 1f else 2.5f
                iv.scaleX = scale; iv.scaleY = scale
                iv.translationX = 0f; iv.translationY = 0f
                return true
            }
        })

        root.setOnTouchListener { _, e ->
            scaleDetector.onTouchEvent(e)
            gestures.onTouchEvent(e)
            true
        }

        executor.execute {
            val list = ImageStore.query(this)
            main.post {
                images = list
                if (list.isEmpty()) finish() else show()
            }
        }
    }

    private fun go(delta: Int) {
        val n = pos + delta
        if (n in images.indices) {
            pos = n
            show()
        }
    }

    private fun show() {
        scale = 1f
        iv.scaleX = 1f; iv.scaleY = 1f
        iv.translationX = 0f; iv.translationY = 0f
        counter.text = "${pos + 1} / ${images.size}"

        val token = ++loadToken
        val uri = images[pos]
        val dm = resources.displayMetrics
        val limit = max(dm.widthPixels, dm.heightPixels) * 2
        executor.execute {
            val bmp: Bitmap? = try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { dec, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val m = max(w, h)
                    if (m > limit) {
                        val f = limit.toFloat() / m
                        dec.setTargetSize((w * f).toInt(), (h * f).toInt())
                    }
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (e: Exception) { null }
            main.post { if (token == loadToken) iv.setImageBitmap(bmp) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }
}
