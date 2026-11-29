package com.vynphone.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Refresh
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
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val SUPABASE_URL =
    "https://qzazmsqvggmagwcqpnpg.supabase.co"

private const val SUPABASE_KEY =
    "sb_publishable_Cvx0peDTQnGtL5S5wUTOpQ_GiiW4iJj"

private const val CALLBACK_URL =
    "com.vynphone.cloud://login-callback"

private const val CLOUD_ENGINE_URL =
    "https://vynphone-public-v2-production.up.railway.app"

private val Navy = Color(0xFF071225)
private val Panel = Color(0xFF112644)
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

private data class CloudPhone(
    val id: String,
    val name: String,
    val androidVersion: String,
    val ram: Int,
    val storage: Int,
    val status: String
)

private fun apiRequest(
    path: String,
    method: String,
    body: JSONObject? = null,
    accessToken: String? = null,
    prefer: String? = null
): String {
    val connection =
        URL("$SUPABASE_URL$path").openConnection() as HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000

        connection.setRequestProperty("apikey", SUPABASE_KEY)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")

        if (!accessToken.isNullOrBlank()) {
            connection.setRequestProperty(
                "Authorization",
                "Bearer $accessToken"
            )
        }

        if (prefer != null) {
            connection.setRequestProperty("Prefer", prefer)
        }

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

        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""

        if (code !in 200..299) {
            val error = try {
                val json = JSONObject(response)
                json.optString(
                    "message",
                    json.optString(
                        "msg",
                        json.optString(
                            "error_description",
                            json.optString("error", "HTTP $code")
                        )
                    )
                )
            } catch (_: Exception) {
                "HTTP $code: $response"
            }
            throw Exception(error)
        }

        return response
    } finally {
        connection.disconnect()
    }
}

// KONEKSI KE RAILWAY CLOUD ENGINE
private suspend fun cloudEngineRequest(
    phoneId: String,
    action: String
): String = withContext(Dispatchers.IO) {

    require(action == "start" || action == "stop") {
        "Aksi Cloud Engine tidak valid."
    }

    val url = URL(
        "$CLOUD_ENGINE_URL/v1/cloudphones/$phoneId/$action"
    )

    val connection = url.openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/json")

        val code = connection.responseCode

        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val response = stream?.bufferedReader()?.use {
            it.readText()
        } ?: ""

        if (code !in 200..299) {
            throw Exception("Cloud Engine HTTP $code: $response")
        }

        response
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
        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("data", JSONObject().put("username", username.trim()))
        }

        val result = JSONObject(
            apiRequest(
                "/auth/v1/signup?redirect_to=$CALLBACK_URL",
                "POST",
                body
            )
        )

        val access = result.optString("access_token").takeIf { it.isNotBlank() }
        val refresh = result.optString("refresh_token").takeIf { it.isNotBlank() }

        if (access != null) {
            AuthResult(true, "Registrasi berhasil!", access, refresh)
        } else {
            AuthResult(true, "Registrasi berhasil! Periksa email untuk verifikasi.")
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

        val result = JSONObject(
            apiRequest("/auth/v1/token?grant_type=password", "POST", body)
        )

        val access = result.optString("access_token")
        val refresh = result.optString("refresh_token")
        if (access.isBlank()) throw Exception("Token login tidak ditemukan.")

        AuthResult(true, "Login berhasil!", access, refresh)
    } catch (e: Exception) {
        AuthResult(false, e.message ?: "Login gagal.")
    }
}

private suspend fun refreshAccount(refreshToken: String): AuthResult =
    withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("refresh_token", refreshToken)
            val result = JSONObject(
                apiRequest(
                    "/auth/v1/token?grant_type=refresh_token",
                    "POST",
                    body
                )
            )
            val access = result.optString("access_token")
            val refresh = result.optString("refresh_token")
            if (access.isBlank()) throw Exception("Token baru tidak ditemukan.")
            AuthResult(true, "Sesi dipulihkan.", access, refresh)
        } catch (e: Exception) {
            AuthResult(false, e.message ?: "Sesi berakhir.")
        }
    }

private suspend fun getUserId(accessToken: String): String =
    withContext(Dispatchers.IO) {
        val result = JSONObject(
            apiRequest("/auth/v1/user", "GET", accessToken = accessToken)
        )
        result.getString("id")
    }

private suspend fun getCloudPhones(accessToken: String): List<CloudPhone> =
    withContext(Dispatchers.IO) {
        val response = apiRequest(
            "/rest/v1/cloud_phones?select=*&order=created_at.desc",
            "GET",
            accessToken = accessToken
        )
        val array = JSONArray(response)
        val result = mutableListOf<CloudPhone>()

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            result.add(
                CloudPhone(
                    id = item.getString("id"),
                    name = item.optString("name", "My CloudPhone"),
                    androidVersion = item.optString("android_version", "Android 15"),
                    ram = item.optInt("ram_gb", 6),
                    storage = item.optInt("storage_gb", 64),
                    status = item.optString("status", "stopped")
                )
            )
        }
        result
    }

private suspend fun createCloudPhone(accessToken: String, name: String) =
    withContext(Dispatchers.IO) {
        val userId = getUserId(accessToken)
        val body = JSONObject().apply {
            put("user_id", userId)
            put("name", name)
            put("android_version", "Android 15")
            put("ram_gb", 6)
            put("storage_gb", 64)
            put("status", "stopped")
        }
        apiRequest(
            "/rest/v1/cloud_phones",
            "POST",
            body,
            accessToken,
            "return=minimal"
        )
    }

private suspend fun deleteCloudPhone(accessToken: String, id: String) =
    withContext(Dispatchers.IO) {
        apiRequest(
            "/rest/v1/cloud_phones?id=eq.$id",
            "DELETE",
            accessToken = accessToken
        )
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
        context.getSharedPreferences("vynphone_session", Context.MODE_PRIVATE)
    }

    var page by remember { mutableStateOf(Page.LOGIN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("Silakan login atau buat akun VynPhone.") }
    var loading by remember { mutableStateOf(false) }
    var accessToken by remember {
        mutableStateOf(preferences.getString("access_token", null))
    }
    val scope = rememberCoroutineScope()

    fun saveSession(access: String, refresh: String?) {
        accessToken = access
        preferences.edit()
            .putString("access_token", access)
            .putString("refresh_token", refresh)
            .apply()
    }

    fun clearSession() {
        accessToken = null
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
                notice = "Sesi berhasil dipulihkan."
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
                notice = "Verifikasi berhasil."
            } else {
                notice = params["error_description"] ?: "Token callback tidak ditemukan."
            }
            onIntentHandled()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Color(0xFF087BFF),
            background = Navy,
            surface = Panel
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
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
                                email.isBlank() || password.isBlank() ||
                                (page == Page.REGISTER && username.isBlank())
                            ) {
                                notice = "Lengkapi semua kolom."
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
                                        saveSession(result.accessToken, result.refreshToken)
                                        page = Page.HOME
                                    }
                                }
                            }
                        },
                        onSwitch = {
                            page = if (page == Page.LOGIN) Page.REGISTER else Page.LOGIN
                            notice = ""
                        }
                    )
                }

                Page.HOME -> {
                    val token = accessToken
                    if (token != null) {
                        HomePage(
                            accessToken = token,
                            notice = notice,
                            onLogout = {
                                clearSession()
                                page = Page.LOGIN
                                notice = "Kamu sudah logout."
                            },
                            onOwner = { page = Page.OWNER }
                        )
                    } else {
                        page = Page.LOGIN
                    }
                }

                Page.OWNER -> {
                    OwnerPage(notice = notice, onBack = { page = Page.HOME })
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
            Text("VynPhone", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("YOUR ANDROID IN THE CLOUD", color = Color.LightGray, fontSize = 10.sp)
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
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        BrandHeader()
        Spacer(Modifier.height(34.dp))
        Text(
            if (register) "Create account" else "Welcome back",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )
        Text("Satu akun untuk mengelola CloudPhone", color = Color.LightGray, fontSize = 12.sp)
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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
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
            modifier = Modifier.fillMaxWidth().height(52.dp)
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
            Text(if (register) "Sudah punya akun? Login" else "Belum punya akun? Daftar")
        }
        Spacer(Modifier.height(12.dp))
        NoticeCard(notice)
    }
}

@Composable
private fun NoticeCard(message: String) {
    if (message.isNotBlank()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Panel),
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

@Composable
private fun HomePage(
    accessToken: String,
    notice: String,
    onLogout: () -> Unit,
    onOwner: () -> Unit
) {
    var phones by remember { mutableStateOf<List<CloudPhone>>(emptyList()) }
    var phoneName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf(notice) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun reloadPhones() {
        loading = true
        try {
            phones = getCloudPhones(accessToken)
            message = "Daftar CloudPhone berhasil diperbarui."
        } catch (e: Exception) {
            message = e.message ?: "Gagal memuat CloudPhone."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(accessToken) { reloadPhones() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader() }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("CloudPhone kamu", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Android 15 • RAM 6 GB • Storage 64 GB", color = Color.LightGray, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("${phones.size} / 5 CloudPhone", color = Cyan, fontWeight = FontWeight.Bold)
                }
            }
        }

        item { NoticeCard(message) }

        item {
            OutlinedTextField(
                value = phoneName,
                onValueChange = { phoneName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nama CloudPhone") },
                placeholder = { Text("Contoh: VynPhone 1") },
                singleLine = true
            )
        }

        item {
            Button(
                onClick = {
                    if (phoneName.isBlank()) {
                        message = "Masukkan nama CloudPhone terlebih dahulu."
                    } else if (phones.size >= 5) {
                        message = "Maksimal 5 CloudPhone untuk satu akun."
                    } else {
                        scope.launch {
                            loading = true
                            try {
                                createCloudPhone(accessToken, phoneName.trim())
                                phoneName = ""
                                message = "CloudPhone berhasil dibuat."
                                reloadPhones()
                            } catch (e: Exception) {
                                message = e.message ?: "Gagal membuat CloudPhone."
                                loading = false
                            }
                        }
                    }
                },
                enabled = !loading && phones.size < 5,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (loading) "MEMPROSES..." else "BUAT CLOUDPHONE")
            }
        }

        item {
            OutlinedButton(
                onClick = { scope.launch { reloadPhones() } },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Refresh daftar")
            }
        }

        if (phones.isEmpty() && !loading) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Text(
                        "Belum ada CloudPhone. Buat CloudPhone pertamamu di atas.",
                        modifier = Modifier.padding(16.dp),
                        color = Color.LightGray
                    )
                }
            }
        }

        items(phones, key = { it.id }) { phone ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = Cyan)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(phone.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                "${phone.androidVersion} • RAM ${phone.ram} GB • ${phone.storage} GB",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            phone.status.uppercase(),
                            color = if (phone.status == "running") Cyan else Color.LightGray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Koneksi ke VynPhone Cloud Engine.",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        val response = cloudEngineRequest(phone.id, "start")
                                        val result = JSONObject(response)
                                        message =
                                            "Respons START: ${result.optString("status", "diterima")}"
                                    } catch (e: Exception) {
                                        message = e.message ?: "Gagal mengirim START."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("START")
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        val response = cloudEngineRequest(phone.id, "stop")
                                        val result = JSONObject(response)
                                        message =
                                            "Respons STOP: ${result.optString("status", "diterima")}"
                                    } catch (e: Exception) {
                                        message = e.message ?: "Gagal mengirim STOP."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("STOP")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    TextButton(
                        onClick = {
                            scope.launch {
                                loading = true
                                try {
                                    deleteCloudPhone(accessToken, phone.id)
                                    message = "CloudPhone dihapus."
                                    reloadPhones()
                                } catch (e: Exception) {
                                    message = e.message ?: "Gagal menghapus CloudPhone."
                                    loading = false
                                }
                            }
                        },
                        enabled = !loading
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(5.dp))
                        Text("Hapus CloudPhone")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Text(
                    "Catatan: tombol START dan STOP saat ini mengirim perintah ke backend Railway. Mesin Android virtual dan streaming jarak jauh belum aktif.",
                    modifier = Modifier.padding(14.dp),
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }
        }

        item {
            OutlinedButton(onClick = onOwner, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Owner Panel (prototype)")
            }
        }

        item {
            TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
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
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrandHeader()
        Text("Owner Panel", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        NoticeCard(notice)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Server Control", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Panel ini masih prototype. Belum ada kontrol server, pemantauan CloudPhone pengguna, atau akses admin khusus.",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("KEMBALI")
        }
    }
}
