package com.example.saccostaboraapp

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var currentScreen by remember { mutableStateOf("auth") }
            var loggedInUser by remember { mutableStateOf("") }

            when (currentScreen) {
                "auth" -> AuthScreen(
                    onLoginSuccess = { email ->
                        loggedInUser = email
                        currentScreen = "account"
                    }
                )
                "account" -> AccountScreen(
                    userEmail = loggedInUser,
                    onDialUssd = { currentScreen = "ussd" },
                    onLogout = { currentScreen = "auth" }
                )
                "ussd" -> UssdScreen(
                    onBack = { currentScreen = "account" }
                )
            }
        }
    }
}

// ==========================================
// 1. AUTH SCREEN (LOGIN, REGISTER, FORGOT PASSWORD)
// ==========================================
@Composable
fun AuthScreen(onLoginSuccess: (String) -> Unit) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    var isLoginMode by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    fun isPasswordStrong(pass: String): Boolean {
        val hasUpper = pass.any { it.isUpperCase() }
        val hasLower = pass.any { it.isLowerCase() }
        val hasDigit = pass.any { it.isDigit() }
        val hasSpecial = pass.any { !it.isLetterOrDigit() }
        return pass.length >= 8 && hasUpper && hasLower && hasDigit && hasSpecial
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (isLoginMode) "Karibu Tena" else "Tengeneza Akaunti", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))

        TextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        TextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        if (!isLoginMode) {
            Text("Password lazima iwe na: Herufi kubwa, ndogo, namba, alama, na isipungue 8.", fontSize = 12.sp, color = Color.Gray)
        }
        Spacer(modifier = Modifier.height(24.dp))

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = {
                    if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(context, "Tafadhali weka Email halali (Mfano: jina@gmail.com)", Toast.LENGTH_LONG).show()
                        return@Button
                    }

                    isLoading = true

                    if (isLoginMode) {
                        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) onLoginSuccess(email)
                            else Toast.makeText(context, "Kosa: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        if (!isPasswordStrong(password)) {
                            Toast.makeText(context, "Password yako ni dhaifu. Fuata masharti.", Toast.LENGTH_LONG).show()
                            isLoading = false
                            return@Button
                        }

                        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) {
                                Toast.makeText(context, "Akaunti imetengenezwa! Karibu.", Toast.LENGTH_LONG).show()
                                onLoginSuccess(email)
                            } else {
                                Toast.makeText(context, "Kosa: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (isLoginMode) "Ingia (Login)" else "Sajili (Register)")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = { isLoginMode = !isLoginMode }) {
            Text(if (isLoginMode) "Huna akaunti? Sajili hapa" else "Una akaunti? Ingia hapa")
        }

        if (isLoginMode) {
            TextButton(
                onClick = {
                    if (Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        auth.sendPasswordResetEmail(email).addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                Toast.makeText(context, "Barua pepe ya kubadilisha password imetumwa kwa $email", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Kosa: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    } else {
                        Toast.makeText(context, "Weka email yako kwanza ili utumiwe link", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("Umesahau Password?", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ==========================================
// 2. ACCOUNT SCREEN (BAADA YA LOGIN)
// ==========================================
@Composable
fun AccountScreen(userEmail: String, onDialUssd: () -> Unit, onLogout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Akaunti Yako", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Umeingia kama: $userEmail", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(48.dp))

        // Tumetumia Emoji badala ya Icon kuepuka makosa ya library
        Text("📞", fontSize = 64.sp)

        Spacer(modifier = Modifier.height(16.dp))
        Text("Bonyeza hapa kupiga *146*05#", fontSize = 18.sp)
        Text("(Kuweka Mchango au Kuangalia Salio)", fontSize = 14.sp, color = Color.Gray)

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onDialUssd,
            modifier = Modifier.fillMaxWidth().height(60.dp)
        ) {
            Text("Piga USSD (*146*05#)", fontSize = 18.sp)
        }

        Spacer(modifier = Modifier.height(48.dp))
        TextButton(onClick = onLogout) {
            Text("Toka (Log Out)", color = MaterialTheme.colorScheme.error)
        }
    }
}

// ==========================================
// 3. USSD SIMULATOR (HATUA KWA HATUA)
// ==========================================
@Composable
fun UssdScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()

    var ussdStep by remember { mutableIntStateOf(1) }
    var amount by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column {
            Text(
                text = "USSD *146*05#",
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Green
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (ussdStep) {
                1 -> {
                    Text(
                        text = "SACCOS TABORA\n\nChagua huduma:\n1. Weka Mchango\n2. Salio langu\n3. Toka",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = { ussdStep = 2 }, modifier = Modifier.fillMaxWidth()) { Text("Bonyeza 1 (Weka Mchango)") }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray), modifier = Modifier.fillMaxWidth()) { Text("Bonyeza 3 (Toka)") }
                }
                2 -> {
                    Text(
                        text = "Weka kiasi cha mchango (TSh):",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Kiasi") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            if (amount.isNotEmpty()) {
                                ussdStep = 3
                                isProcessing = true
                                MainScope().launch {
                                    delay(2500)
                                    isProcessing = false
                                    ussdStep = 4
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Tuma (Send)") }
                }
                3 -> {
                    Text(
                        text = "Inatuma ombi...\nTafadhali subiri.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color.Yellow
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    CircularProgressIndicator(color = Color.Green)
                }
                4 -> {
                    Text(
                        text = "Thibitisha malipo ya TSh $amount.\n\nWeka PIN yako ya siri:",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("PIN (Mfano: 1234)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            if (pin.length >= 4) {
                                ussdStep = 5
                                val contribution = hashMapOf(
                                    "memberName" to FirebaseAuth.getInstance().currentUser?.email,
                                    "amount" to (amount.toIntOrNull() ?: 0),
                                    "status" to "Success",
                                    "timestamp" to com.google.firebase.Timestamp.now()
                                )
                                db.collection("contributions").add(contribution)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Thibitisha (Send PIN)") }
                }
                5 -> {
                    Text(
                        text = "Mchango wa TSh $amount umepokelewa.\n\nAsante kwa kuweka akiba yako.\n\nSMS: Malipo yamekamilika.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color.Green
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            Toast.makeText(context, "Mchango umepokelewa!", Toast.LENGTH_SHORT).show()
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Toka (Exit)") }
                }
            }
        }
    }
}