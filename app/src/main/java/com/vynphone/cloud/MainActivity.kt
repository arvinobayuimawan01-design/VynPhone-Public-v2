package com.vynphone.cloud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val SUPABASE_URL =
    "https://qzazmsqvggmagwcqpnpg.supabase.co"

private const val SUPABASE_KEY =
    "sb_publishable_Cvx0peDTQnGtL5S5wUTOpQ_GiiW4iJj"

private val Navy = Color(0xFF071225)
private val Panel = Color(0xFF112644)
private val Blue = Color(0xFF087BFF)
private val Cyan = Color(0xFF16D8F5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VynPhoneApp() }
    }
}

private enum class Page {
    LOGIN, REGISTER, HOME, OWNER
}

private data class AuthResult(
    val accessToken: String,
    val message: String
)

private suspend fun supabaseAuth(
    email: String,
    password: String,
    username: String,
    register: Boolean
): AuthResult = withContext(Dispatchers.IO) {

    val endpoint = if (register) {
        "$SUPABASE_URL/auth/v1/signup"
    } else {
        "$SUPABASE_URL/auth/v1/token?grant_type=password"
    }

    val connection = URL(endpoint).openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.doOutput = true

        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("apikey", SUPABASE_KEY)

        val body = JSONObject().apply {
            put("email", email)
            put("password", password)

            if (register) {
                put(
                    "data",
                    JSONObject().put("username", username)
                )
            }
        }

        connection.outputStream.use {
            it.write(body.toString().toByteArray(Charsets.UTF_8))
        }

        val status = connection.responseCode

        val responseText = if (status in 200..299) {
            connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            connection.errorStream?.bufferedReader()?.use {
                it.readText()
            } ?: "Permintaan gagal. Coba lagi."
        }

        val response = JSONObject(responseText)

        if (status !in 200..299) {
            val error = response.optString(
                "msg",
                response.optString(
                    "message",
                    response.optString(
                        "error_description",
                        "Terjadi kesalahan. Periksa data akun kamu."
                    )
                )
            )
            throw Exception(error)
        }

        val token = response.optString("access_token", "")

        if (register && token.isEmpty()) {
            AuthResult(
                "",
                "Pendaftaran berhasil dikirim. Periksa email kamu untuk verifikasi sebelum login."
            )
        } else {
            AuthResult(token, "Berhasil!")
        }

    } finally {
        connection.disconnect()
    }
}

@Composable
fun VynPhoneApp() {
    var page by remember { mutableStateOf(Page.LOGIN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var notice by remember {
        mutableStateOf("Masuk atau buat akun VynPhone.")
    }
    var loading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Blue,
            background = Navy,
            surface = Panel
        )
    ) {
        Surface(
            Modifier.fillMaxSize(),
            color = Navy
        ) {
            when (page) {
                Page.LOGIN, Page.REGISTER -> {
                    AuthPage(
                        register = page == Page.REGISTER,
                        email = email,
                        onEmail = { email = it },
                        password = password,
                        onPassword = { password = it },
                        displayName = displayName,
                        onDisplayName = { displayName = it },
                        notice = notice,
                        loading = loading,
                        onSubmit = {
                            if (email.isBlank() || password.isBlank()) {
                                notice = "Email dan password wajib diisi."
                            } else if (
                                page == Page.REGISTER &&
                                displayName.isBlank()
                            ) {
                                notice = "Nama pengguna wajib diisi."
                            } else if (password.length < 6) {
                                notice = "Password minimal 6 karakter."
                            } else {
                                scope.launch {
                                    loading = true
                                    notice = "Menghubungkan ke server..."

                                    try {
                                        val result = supabaseAuth(
                                            email.trim(),
                                            password,
                                            displayName.trim(),
                                            page == Page.REGISTER
                                        )

                                        notice = result.message

                                        if (result.accessToken.isNotEmpty()) {
                                            page = Page.HOME
                                            notice = "Login berhasil. Selamat datang di VynPhone!"
                                        }
                                    } catch (e: Exception) {
                                        notice = e.message
                                            ?: "Koneksi gagal. Coba lagi."
                                    } finally {
                                        loading = false
                                    }
                                }
                            }
                        },
                        onSwitch = {
                            notice = "Silakan isi data akun kamu."
                            page = if (page == Page.LOGIN) {
                                Page.REGISTER
                            } else {
                                Page.LOGIN
                            }
                        }
                    )
                }

                Page.HOME -> HomePage(
                    notice = notice,
                    onStart = {
                        notice = "Backend CloudPhone belum tersedia."
                    },
                    onReconnect = {
                        notice = "Belum ada sesi CloudPhone."
                    },
                    onRemote = {
                        notice = "Remote Screen memerlukan server streaming."
                    },
                    onOwner = {
                        page = Page.OWNER
                    },
                    onLogout = {
                        page = Page.LOGIN
                        password = ""
                        notice = "Kamu sudah logout."
                    }
                )

                Page.OWNER -> OwnerPage(
                    notice = notice,
                    onBack = { page = Page.HOME },
                    onAction = {
                        notice = "Fitur Owner membutuhkan verifikasi server."
                    }
                )
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Cloud,
            contentDescription = null,
            tint = Cyan,
            modifier = Modifier.size(38.dp)
        )

        Spacer(Modifier.width(10.dp))

        Column {
            Text(
                "VynPhone",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "YOUR ANDROID IN THE CLOUD",
                color = Color.LightGray,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun AuthPage(
    register: Boolean,
    email: String,
    onEmail: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    displayName: String,
    onDisplayName: (String) -> Unit,
    notice: String,
    loading: Boolean,
    onSubmit: () -> Unit,
    onSwitch: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        BrandHeader()

        Spacer(Modifier.height(34.dp))

        Text(
            if (register) "Create account" else "Welcome back",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Public access • Satu akun untuk mengelola CloudPhone",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(20.dp))

        if (register) {
            OutlinedTextField(
                value = displayName,
                onValueChange = onDisplayName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nama pengguna") },
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = onEmail,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPassword,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = onSubmit,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    if (register) "CREATE ACCOUNT" else "LOGIN"
                )
            }
        }

        TextButton(
            onClick = onSwitch,
            enabled = !loading,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                if (register) {
                    "Sudah punya akun? Login"
                } else {
                    "Belum punya akun? Daftar"
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        NoticeCard(notice)

        Spacer(Modifier.height(16.dp))

        Text(
            "VynPhone Public v2",
            color = Color.Gray,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun HomePage(
    notice: String,
    onStart: () -> Unit,
    onReconnect: () -> Unit,
    onRemote: () -> Unit,
    onOwner: () -> Unit,
    onLogout: () -> Unit
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { BrandHeader() }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "MY CLOUDPHONE",
                        fontWeight = FontWeight.Bold,
                        color = Cyan
                    )
                    Text(
                        "Android 15",
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "RAM target: 6 GB • Storage target: 64 GB",
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )
                    Text(
                        "0 / 5 CloudPhone dibuat",
                        color = Color.LightGray
                    )
                    Text(
                        "Spesifikasi target belum dialokasikan.",
                        color = Color(0xFFFFD180),
                        fontSize = 12.sp
                    )
                }
            }
        }

        item {
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("＋ CREATE / START CLOUDPHONE")
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReconnect,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reconnect")
                }

                OutlinedButton(
                    onClick = onRemote,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Remote Screen")
                }
            }
        }

        item { NoticeCard(notice) }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                )
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Devices,
                            contentDescription = null,
                            tint = Cyan
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "CloudPhone List",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Belum ada CloudPhone. Backend perlu dibuat terlebih dahulu.",
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOwner,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.AdminPanelSettings,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text("OWNER PANEL")
            }
        }

        item {
            TextButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Logout")
            }
        }
    }
}

@Composable
private fun OwnerPage(
    notice: String,
    onBack: () -> Unit,
    onAction: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BrandHeader()

        Text(
            "OWNER PANEL",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Cyan
        )

        NoticeCard(
            "Panel Owner masih berupa tampilan. Hak akses Owner harus diverifikasi server."
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Panel
            )
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    "User Management",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Daftar pengguna akan tampil setelah API backend tersedia.",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "CloudPhone Management",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Pantau perangkat dan status CloudPhone.",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )
            }
        }

        Button(
            onClick = onAction,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("REFRESH USERS")
        }

        Button(
            onClick = onAction,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("MANAGE CLOUDPHONES")
        }

        NoticeCard(notice)

        Spacer(Modifier.weight(1f))

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("BACK")
        }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF26354A)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text,
            Modifier
                .fillMaxWidth()
                .padding(13.dp),
            color = Color(0xFFFFDDA0),
            fontSize = 12.sp
        )
    }
}
