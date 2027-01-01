package com.jnet.snappyedit

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.jnet.snappyedit.core.Diag
import com.jnet.snappyedit.core.ErrorCodes
import com.jnet.snappyedit.core.SettingsStore
import com.jnet.snappyedit.ui.SnappyRoot
import com.jnet.snappyedit.ui.theme.SnappyTheme

class MainActivity : ComponentActivity() {

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Diag.info(
            ErrorCodes.STORE_SAVE,
            "MainActivity",
            "Legacy storage permission granted=$granted (API ${Build.VERSION.SDK_INT})"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diag.init(applicationContext)
        SettingsStore.init(applicationContext)
        enableEdgeToEdge()
        // Prevent the screensaver / lock screen from appearing while the editor is in use.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        setContent {
            SnappyTheme {
                SnappyRoot()
            }
        }
    }
}
