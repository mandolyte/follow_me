package com.followme.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.followme.app.data.WalkRepository
import com.followme.app.ui.FollowMeApp
import com.followme.app.ui.FollowMeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WalkRepository.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            FollowMeTheme {
                FollowMeApp()
            }
        }
    }
}
