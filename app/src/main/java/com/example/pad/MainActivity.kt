package com.example.pad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.pad.ui.screens.EnrollmentScreen
import com.example.pad.ui.screens.DetectionScreen
import com.example.pad.ui.theme.PadTheme
import com.example.pad.viewmodel.BiometricAuthViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PadTheme {
                BiometricAuthApp()
            }
        }
    }
}

@Composable
fun BiometricAuthApp() {
    val navController = rememberNavController()
    val viewModel: BiometricAuthViewModel = viewModel()
    val context = LocalContext.current
    
    // Configurar contexto en el ViewModel
    LaunchedEffect(Unit) {
        viewModel.setContext(context)
    }
    
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "enrollment",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("enrollment") {
                EnrollmentScreen(
                    viewModel = viewModel,
                    onNavigateToDetection = {
                        navController.navigate("detection") {
                            // Opcional: limpiar la pila para evitar volver atrás
                            // popUpTo("enrollment") { inclusive = true }
                        }
                    }
                )
            }
            
            composable("detection") {
                DetectionScreen(
                    viewModel = viewModel,
                    onNavigateToEnrollment = {
                        navController.navigate("enrollment") {
                            // Limpiar la secuencia actual al cambiar de pantalla
                            viewModel.clearCurrentSequence()
                        }
                    }
                )
            }
        }
    }
}