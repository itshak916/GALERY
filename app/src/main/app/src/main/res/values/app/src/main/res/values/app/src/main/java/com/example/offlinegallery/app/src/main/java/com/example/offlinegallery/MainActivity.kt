package com.example.offlinegallery

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Executors

class SquareImageView(context: android.content.Context) : ImageView(context) {
    override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, w)
}

class MainActivity : Activity() {

    private lateinit var grid: GridView
    private lateinit var empty: TextView
    private var images: List<Uri> = emptyList()

    private val executor = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<Uri, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).toInt()
    ) {
        override fun sizeOf(key: Uri, value: Bitmap) = value.byteCount
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK

        grid = GridView(this).apply {
            numColumns = 3
            horizontalSpacing = 3
            verticalSpacing = 3
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            setBackgroundColor(Color.BLACK)
            adapter = Adapter()
            setOnItemClickListener { _, _, pos, _ ->
                startActivity(Intent(this@MainActivity, ViewerActivity::class.java)
                    .putExtra("pos", pos))
            }
        }
        empty = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 18f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(grid, ViewGroup.LayoutParams(-1, -1))
            addView(empty, FrameLayout.LayoutParams(-1, -1))
        })
    }

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
            == PackageManager.PERMISSION_GRANTED) {
            load()
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 1)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) {
            load()
        } else {
            showEmpty(getString(R.string.no_permission))
        }
    }

    private fun load() {
        executor.execute {
            val list = ImageStore.query(this)
            main.post {
                images = list
                (grid.adapter as BaseAdapter).notifyDataSetChanged()
                if (list.isEmpty()) showEmpty(getString(R.string.no_images))
                else empty.visibility = View.GONE
            }
        }
    }

    private fun showEmpty(msg: String) {
        empty.text = msg
        empty.visibility = View.VISIBLE
    }

    inner class Adapter : BaseAdapter() {
        override fun getCount() = images.size
        override fun getItem(p: Int) = images[p]
        override fun getItemId(p: Int) = p.toLong()

        override fun getView(p: Int, convert: View?, parent: ViewGroup): View {
            val iv = (convert as? SquareImageView) ?: SquareImageView(this@MainActivity).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.DKGRAY)
            }
            val uri = images[p]
            iv.tag = uri
            val cached = cache.get(uri)
            if (cached != null) {
                iv.setImageBitmap(cached)
            } else {
                iv.setImageBitmap(null)
                executor.execute {
                    val bmp = try {
                        contentResolver.loadThumbnail(uri, Size(300, 300), null)
                    } catch (e: Exception) { null }
                    if (bmp != null) {
                        cache.put(uri, bmp)
                        main.post { if (iv.tag == uri) iv.setImageBitmap(bmp) }
                    }
                }
            }
            return iv
        }
    }
}
