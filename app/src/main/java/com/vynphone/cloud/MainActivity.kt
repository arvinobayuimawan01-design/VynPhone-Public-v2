
package com.vynphone.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val SUPABASE_URL =
    "https://qzazmsqvggmagwcqpnpg.supabase.co"

private const val SUPABASE_KEY =
    "sb_publishable_Cvx0peDTQnGtL5S5wUTOpQ_GiiW4iJj"

private const val CALLBACK_URL =
    "com.vynphone.cloud://login-callback"

private val Navy = Color(0xFF071225)
private val Panel = Color(0xFF112644)
private val Blue = Color(0xFF087BFF)
private val Cyan = Color(0xFF16D8F5)

class MainActivity : ComponentActivity() {

    var incomingIntent by mutableStateOf<Intent?>(null)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingIntent = intent

        setContent {
            VynPhoneApp(
                incomingIntent = incomingIntent,
                onIntentHandled = { incomingIntent = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntent = intent
    }
}

private enum class Page {
    LOGIN, REGISTER, HOME, OWNER
}

private data class AuthResult(
    val success: Boolean,
    val message: String,
    val accessToken: String? = null,
    val refreshToken: String? = null
)

private fun apiRequest(
    path: String,
    method: String,
    body: JSONObject? = null
): JSONObject {
    val connection = URL("$SUPABASE_URL$path")
        .openConnection() as HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("apikey", SUPABASE_KEY)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")

        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
        }

        val code = connection.responseCode
        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val response = stream?.bufferedReader()?.use {
            it.readText()
        } ?: "{}"

        val json = JSONObject(response)

        if (code !in 200..299) {
            val error = json.optString(
                "msg",
                json.optString(
                    "message",
                    json.optString(
                        "error_description",
                        json.optString("error", "HTTP $code")
                    )
                )
            )
            throw Exception(error)
        }

        return json
    } finally {
        connection.disconnect()
    }
}

private suspend fun registerAccount(
    username: String,
    email: String,
    password: String
): AuthResult = withContext(Dispatchers.IO) {
    try {
        val redirect = URLEncoder.encode(CALLBACK_URL, "UTF-8")

        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("data", JSONObject().put("username", username.trim()))
        }

        val result = apiRequest(
            "/auth/v1/signup?redirect_to=$redirect",
            "POST",
            body
        )

        val access = result.optString("access_token")
            .takeIf { it.isNotBlank() }
        val refresh = result.optString("refresh_token")
            .takeIf { it.isNotBlank() }

        if (access != null) {
            AuthResult(
                true,
                "Registrasi berhasil. Akun sudah aktif.",
                access,
                refresh
            )
        } else {
            AuthResult(
                true,
                "Registrasi berhasil! Periksa email untuk verifikasi sebelum login."
            )
        }
    } catch (e: Exception) {
        AuthResult(false, e.message ?: "Registrasi gagal.")
    }
}

private suspend fun loginAccount(
    email: String,
    password: String
): AuthResult = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }

        val result = apiRequest(
            "/auth/v1/token?grant_type=password",
            "POST",
            body
        )

        val access = result.optString("access_token")
        val refresh = result.optString("refresh_token")

        if (access.isBlank()) {
            throw Exception("Token login tidak ditemukan.")
        }

        AuthResult(true, "Login berhasil!", access, refresh)
    } catch (e: Exception) {
        AuthResult(false, e.message ?: "Login gagal.")
    }
}

private suspend fun refreshAccount(
    refreshToken: String
): AuthResult = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject().put("refresh_token", refreshToken)

        val result = apiRequest(
            "/auth/v1/token?grant_type=refresh_token",
            "POST",
            body
        )

        val access = result.optString("access_token")
        val refresh = result.optString("refresh_token")

        if (access.isBlank()) {
            throw Exception("Token baru tidak ditemukan.")
        }

        AuthResult(
            true,
            "Sesi berhasil dipulihkan.",
            access,
            refresh
        )
    } catch (e: Exception) {
        AuthResult(false, e.message ?: "Sesi berakhir.")
    }
}

private fun callbackParams(uri: Uri): Map<String, String> {
    val values = mutableMapOf<String, String>()

    fun parse(source: String?) {
        source?.split("&")?.forEach {
            val parts = it.split("=", limit = 2)
            if (parts.isNotEmpty()) {
                values[Uri.decode(parts[0])] =
                    Uri.decode(parts.getOrElse(1) { "" })
            }
        }
    }

    parse(uri.query)
    parse(uri.fragment)
    return values
}

@Composable
fun VynPhoneApp(
    incomingIntent: Intent?,
    onIntentHandled: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    val preferences = remember {
        context.getSharedPreferences(
            "vynphone_session",
            Context.MODE_PRIVATE
        )
    }

    var page by remember { mutableStateOf(Page.LOGIN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var notice by remember {
        mutableStateOf("Silakan login atau buat akun VynPhone.")
    }
    var loading by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    fun saveSession(access: String, refresh: String?) {
        preferences.edit()
            .putString("access_token", access)
            .putString("refresh_token", refresh)
            .apply()
    }

    fun clearSession() {
        preferences.edit().clear().apply()
    }

    LaunchedEffect(Unit) {
        val refresh = preferences.getString("refresh_token", null)

        if (!refresh.isNullOrBlank()) {
            loading = true
            val result = refreshAccount(refresh)
            loading = false

            if (result.success && result.accessToken != null) {
                saveSession(result.accessToken, result.refreshToken)
                page = Page.HOME
                notice = "Sesi VynPhone berhasil dipulihkan."
            } else {
                clearSession()
                notice = "Sesi berakhir. Silakan login kembali."
            }
        }
    }

    LaunchedEffect(incomingIntent) {
        val uri = incomingIntent?.data

        if (uri != null && uri.scheme == "com.vynphone.cloud") {
            val params = callbackParams(uri)
            val access = params["access_token"]
            val refresh = params["refresh_token"]

            if (!access.isNullOrBlank()) {
                saveSession(access, refresh)
                page = Page.HOME
                notice = "Email berhasil diverifikasi. Selamat datang!"
            } else {
                notice = params["error_description"]
                    ?: "Callback diterima, tetapi token login tidak ditemukan."
            }

            onIntentHandled()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Blue,
            background = Navy,
            surface = Panel
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Navy
        ) {
            when (page) {
                Page.LOGIN, Page.REGISTER -> {
                    AuthPage(
                        register = page == Page.REGISTER,
                        username = username,
                        onUsername = { username = it },
                        email = email,
                        onEmail = { email = it },
                        password = password,
                        onPassword = { password = it },
                        notice = notice,
                        loading = loading,
                        onSubmit = {
                            if (
                                email.isBlank() ||
                                password.isBlank() ||
                                (page == Page.REGISTER && username.isBlank())
                            ) {
                                notice = "Lengkapi semua kolom terlebih dahulu."
                            } else if (password.length < 6) {
                                notice = "Password minimal 6 karakter."
                            } else {
                                scope.launch {
                                    loading = true

                                    val result = if (page == Page.REGISTER) {
                                        registerAccount(username, email, password)
                                    } else {
                                        loginAccount(email, password)
                                    }

                                    loading = false
                                    notice = result.message

                                    if (result.success && result.accessToken != null) {
                                        saveSession(
                                            result.accessToken,
                                            result.refreshToken
                                        )
                                        page = Page.HOME
                                    }
                                }
                            }
                        },
                        onSwitch = {
                            page = if (page == Page.LOGIN) {
                                Page.REGISTER
                            } else {
                                Page.LOGIN
                            }
                            notice = ""
                        }
                    )
                }

                Page.HOME -> {
                    HomePage(
                        notice = notice,
                        onLogout = {
                            clearSession()
                            page = Page.LOGIN
                            notice = "Kamu sudah logout."
                        },
                        onOwner = { page = Page.OWNER }
                    )
                }

                Page.OWNER -> {
                    OwnerPage(
                        notice = notice,
                        onBack = { page = Page.HOME }
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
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
    username: String,
    onUsername: (String) -> Unit,
    email: String,
    onEmail: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    notice: String,
    loading: Boolean,
    onSubmit: () -> Unit,
    onSwitch: () -> Unit
) {
    Column(
        modifier = Modifier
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
            "Satu akun untuk mengelola CloudPhone",
            color = Color.LightGray,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(20.dp))

        if (register) {
            OutlinedTextField(
                value = username,
                onValueChange = onUsername,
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
                    color = Color.White
                )
            } else {
                Text(if (register) "CREATE ACCOUNT" else "LOGIN")
            }
        }

        TextButton(
            onClick = onSwitch,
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
    }
}

@Composable
private fun HomePage(
    notice: String,
    onLogout: () -> Unit,
    onOwner: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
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
                        "Backend CloudPhone belum tersedia.",
                        color = Color(0xFFFFD180),
                        fontSize = 12.sp
                    )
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
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Devices,
                            contentDescription = null,
                            tint = Cyan
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("CloudPhone List", fontWeight = FontWeight.Bold)
                    }

                    Text(
                        "Belum ada perangkat CloudPhone.",
                        color = Color.LightGray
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
                Text("LOGOUT")
            }
        }
    }
}

@Composable
private fun OwnerPage(
    notice: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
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
            notice.ifBlank {
                "Panel Owner masih berupa prototype."
            }
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Panel
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    "SERVER CONTROL",
                    color = Cyan,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))
                Text("CloudPhone backend belum terhubung.")
                Text("Kontrol perangkat belum aktif.")
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("BACK TO HOME")
        }
    }
}

@Composable
private fun NoticeCard(message: String) {
    if (message.isNotBlank()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Panel
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(14.dp),
                color = Color.White,
                fontSize = 13.sp
            )
        }
    }
}
