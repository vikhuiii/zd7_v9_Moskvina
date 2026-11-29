package com.example.zd7_moskvina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.zd7_moskvina.ui.AppRoot
import com.example.zd7_moskvina.ui.AppViewModel
import com.example.zd7_moskvina.ui.UniTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UniTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val vm: AppViewModel = viewModel()
                    AppRoot(vm)
                }
            }
        }
    }
}