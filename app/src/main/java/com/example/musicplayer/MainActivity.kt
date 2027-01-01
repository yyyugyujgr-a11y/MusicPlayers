package com.example.musicplayer

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null
    private val items = ArrayList<MediaItem>()
    private val titles = ArrayList<String>()
    private lateinit var adapter: ArrayAdapter<String>

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { loadSongs() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(24, 64, 24, 24)
        }
        val title = TextView(this).apply {
            text = "موسيقاي"
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 24)
        }
        val list = ListView(this)
        adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_list_item_1, titles
        ) {
            override fun getView(p: Int, c: View?, parent: ViewGroup): View {
                val v = super.getView(p, c, parent) as TextView
                v.setTextColor(Color.WHITE)
                return v
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            controller?.let {
                it.setMediaItems(items, position, 0L)
                it.prepare()
                it.play()
            }
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val prev = Button(this).apply { text = "السابق" }
        val play = Button(this).apply { text = "تشغيل / إيقاف" }
        val next = Button(this).apply { text = "التالي" }
        prev.setOnClickListener { controller?.seekToPreviousMediaItem() }
        next.setOnClickListener { controller?.seekToNextMediaItem() }
        play.setOnClickListener {
            controller?.let { if (it.isPlaying) it.pause() else it.play() }
        }
        buttons.addView(prev)
        buttons.addView(play)
        buttons.addView(next)

        root.addView(title)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(buttons)
        setContentView(root)

        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener(
            { controller = future.get() },
            ContextCompat.getMainExecutor(this)
        )

        val audioPerm = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
        val perms = ArrayList<String>()
        perms.add(audioPerm)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)

        if (ContextCompat.checkSelfPermission(this, audioPerm) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            permLauncher.launch(perms.toTypedArray())
        }
    }

    private fun loadSongs() {
        items.clear()
        titles.clear()
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE)
        contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            MediaStore.Audio.Media.IS_MUSIC + " != 0",
            null,
            MediaStore.Audio.Media.TITLE + " ASC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            while (c.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)
                )
                val name = c.getString(titleCol) ?: "؟"
                titles.add(name)
                items.add(
                    MediaItem.Builder()
                        .setUri(uri)
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(name).build())
                        .build()
                )
            }
        }
        adapter.notifyDataSetChanged()
    }

    override fun onDestroy() {
        controller?.release()
        super.onDestroy()
    }
}
