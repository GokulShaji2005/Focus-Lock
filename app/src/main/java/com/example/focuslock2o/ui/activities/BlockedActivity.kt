package com.example.focuslock2o.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.focuslock2o.ui.theme.FocusLock2OTheme
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import com.example.focuslock2o.R
import com.example.focuslock2o.ui.theme.Indigo
import com.example.focuslock2o.ui.theme.IndigoDeep
import com.example.focuslock2o.ui.theme.Mint
import java.text.DateFormat
import java.util.Date

class BlockedActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_PACKAGE = "blocked_package"

        private const val EXTRA_UNTIL = "blocked_until"

        /** [until] is when a timed block ends, or 0 for a block until midnight. */
        fun intent(context: Context, packageName: String, until: Long): Intent =
            Intent(context, BlockedActivity::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                .putExtra(EXTRA_UNTIL, until)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        
        // Remove entry animation
        window.setWindowAnimations(0)

        // Prevent users from going back to the locked app
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goToHomeScreen()
            }
        })

        val appName = blockedAppName()
        val until = intent.getLongExtra(EXTRA_UNTIL, 0)
        val opensAgain = if (until == 0L) "at midnight"
        else "at " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(until))

        val appIcon = blockedAppIcon()

        setContent {
            // The block screen is always dark, whatever the phone's theme.
            FocusLock2OTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(IndigoDeep, Color(0xFF07060F))))
                        .safeDrawingPadding()
                        .padding(32.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(Indigo.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                tint = Mint,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(32.dp))
                        Text(
                            text = "Time's up",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            appIcon?.let {
                                Image(
                                    bitmap = it,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(text = appName, fontSize = 20.sp, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Opens again $opensAgain",
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                    Button(
                        onClick = { goToHomeScreen() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        Text("Go to Home Screen")
                    }
                }
            }
        }
    }

    private fun blockedAppIcon(): ImageBitmap? {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: return null
        return runCatching {
            packageManager.getApplicationIcon(packageName).toBitmap().asImageBitmap()
        }.getOrNull()
    }

    private fun blockedAppName(): String {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: return "this app"
        return runCatching {
            packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        }.getOrDefault("this app")
    }

    private fun goToHomeScreen() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
        finish()
        // Remove exit animation
        overridePendingTransition(0, 0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Ensure no animations when brought to front
        overridePendingTransition(0, 0)
    }
}
