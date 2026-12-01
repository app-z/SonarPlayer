package com.kmp.sonarplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.os.Environment
import android.provider.Settings
import android.net.Uri
import androidx.lifecycle.lifecycleScope
import com.kmp.sonarplayer.di.appModule
import com.kmp.sonarplayer.musicmeta.androidMusicMetaModule
import com.kmp.sonarplayer.domain.repository.MusicRepository
import com.kmp.sonarplayer.player.AndroidAudioContext
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class MainActivity : ComponentActivity() {

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) refreshLibrary()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Remove any example Koin app; start our real application graph.
        AndroidAudioContext.appContext = applicationContext
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                androidContext(applicationContext)
                modules(appModule, androidMusicMetaModule)
            }
        }

        requestAudioPermission()
        requestAllFilesAccessIfPossible()

        setContent {
            App()
        }
    }

    /**
     * Optional: on Android 11+ raw `File` access to public folders (Music, etc.)
     * requires "All files access". We already read via MediaStore + Download fallback;
     * this requests all-files access so scanning `Music` and other folders works too.
     */
    private fun requestAllFilesAccessIfPossible() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            runCatching {
                val intent = android.content.Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    .setData(Uri.parse("package:$packageName"))
                startActivity(intent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshLibrary()
    }

    private fun requestAudioPermission() {
        val permission = audioPermissionName()
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            refreshLibrary()
        } else {
            audioPermissionLauncher.launch(permission)
        }
    }

    private fun audioPermissionName(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun refreshLibrary() {
        lifecycleScope.launch {
            runCatching {
                GlobalContext.get().get<MusicRepository>().refresh()
            }
        }
    }
}
