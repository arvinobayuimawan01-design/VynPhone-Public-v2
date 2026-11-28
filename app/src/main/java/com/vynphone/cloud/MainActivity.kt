package com.vynphone.cloud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Person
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

private enum class Page { LOGIN, REGISTER, HOME, OWNER }

@Composable
fun VynPhoneApp() {
    var page by remember { mutableStateOf(Page.LOGIN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("Hubungkan server untuk mulai menggunakan akun.") }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, secondary = Blue, background = Navy, surface = Panel
    )) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            when (page) {
                Page.LOGIN, Page.REGISTER -> AuthPage(
                    register = page == Page.REGISTER,
                    email = email, onEmail = { email = it },
                    password = password, onPassword = { password = it },
                    displayName = displayName, onDisplayName = { displayName = it },
                    notice = notice,
                    onSubmit = { notice = "Server akun belum dikonfigurasi. Login/daftar belum dapat memverifikasi akun." },
                    onSwitch = {
                        notice = "Isi data akun setelah backend tersedia."
                        page = if (page == Page.LOGIN) Page.REGISTER else Page.LOGIN
                    }
                )
                Page.HOME -> HomePage(
                    notice = notice,
                    onStart = { notice = "Belum tersambung: backend CloudPhone belum tersedia." },
                    onReconnect = { notice = "Belum ada sesi CloudPhone untuk disambungkan kembali." },
                    onRemote = { notice = "Remote Screen memerlukan server streaming WebRTC." },
                    onOwner = { page = Page.OWNER },
                    onLogout = { page = Page.LOGIN; notice = "Kamu sudah kembali ke halaman login." }
                )
                Page.OWNER -> OwnerPage(
                    notice = notice,
                    onBack = { page = Page.HOME },
                    onAction = { notice = "Panel Owner menunggu autentikasi role Owner dari backend." }
                )
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Cloud, null, tint = Cyan, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text("VynPhone", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("YOUR ANDROID IN THE CLOUD", color = Color.LightGray, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AuthPage(
    register: Boolean, email: String, onEmail: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    displayName: String, onDisplayName: (String) -> Unit,
    notice: String, onSubmit: () -> Unit, onSwitch: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        BrandHeader()
        Spacer(Modifier.height(34.dp))
        Text(if (register) "Create account" else "Welcome back",
            fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Public access • Satu akun untuk mengelola CloudPhone",
            color = Color.LightGray, fontSize = 12.sp)
        Spacer(Modifier.height(20.dp))
        if (register) {
            OutlinedTextField(displayName, onDisplayName, Modifier.fillMaxWidth(),
                label = { Text("Nama pengguna") }, singleLine = true)
            Spacer(Modifier.height(10.dp))
        }
        OutlinedTextField(email, onEmail, Modifier.fillMaxWidth(),
            label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(password, onPassword, Modifier.fillMaxWidth(),
            label = { Text("Password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(16.dp))
        Button(onClick = onSubmit, Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (register) "CREATE ACCOUNT" else "LOGIN")
        }
        TextButton(onClick = onSwitch, Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (register) "Sudah punya akun? Login" else "Belum punya akun? Daftar")
        }
        Spacer(Modifier.height(12.dp))
        NoticeCard(notice)
        Spacer(Modifier.height(16.dp))
        Text("Prototype UI • Koneksi akun membutuhkan backend",
            color = Color.Gray, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun HomePage(
    notice: String, onStart: () -> Unit, onReconnect: () -> Unit,
    onRemote: () -> Unit, onOwner: () -> Unit, onLogout: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { BrandHeader() }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MY CLOUDPHONE", fontWeight = FontWeight.Bold, color = Cyan)
                    Text("Android 15", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("RAM target: 6 GB  •  Storage target: 64 GB", color = Color.LightGray, fontSize = 13.sp)
                    Text("0 / 5 CloudPhone dibuat", color = Color.LightGray)
                    Text("Target spesifikasi belum dialokasikan oleh aplikasi ini.", color = Color(0xFFFFD180), fontSize = 12.sp)
                }
            }
        }
        item {
            Button(onClick = onStart, Modifier.fillMaxWidth().height(52.dp)) {
                Text("＋  CREATE / START CLOUDPHONE", fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onReconnect, Modifier.weight(1f)) { Text("Reconnect") }
                OutlinedButton(onClick = onRemote, Modifier.weight(1f)) { Text("Remote Screen") }
            }
        }
        item { NoticeCard(notice) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Devices, null, tint = Cyan)
                        Spacer(Modifier.width(10.dp))
                        Text("CloudPhone List", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada CloudPhone. Buat perangkat setelah backend aktif.",
                        color = Color.LightGray, fontSize = 13.sp)
                }
            }
        }
        item {
            OutlinedButton(onClick = onOwner, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AdminPanelSettings, null)
                Spacer(Modifier.width(8.dp))
                Text("OWNER PANEL")
            }
        }
        item { TextButton(onClick = onLogout, Modifier.fillMaxWidth()) { Text("Logout") } }
        item {
            Text("VynPhone Public v2.0 • Prototype client",
                color = Color.Gray, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun OwnerPage(notice: String, onBack: () -> Unit, onAction: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BrandHeader()
        Text("OWNER PANEL", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Cyan)
        NoticeCard("Panel tampilan Owner. Hak akses wajib diverifikasi server; tombol di bawah belum menjalankan tindakan admin.")
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("User Management", fontWeight = FontWeight.Bold)
                Text("Daftar pengguna akan tampil setelah API backend tersedia.", color = Color.LightGray, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Text("CloudPhone Management", fontWeight = FontWeight.Bold)
                Text("Pantau perangkat, status, dan batas maksimal 5 unit per akun.", color = Color.LightGray, fontSize = 13.sp)
            }
        }
        Button(onClick = onAction, Modifier.fillMaxWidth()) { Text("REFRESH USERS") }
        Button(onClick = onAction, Modifier.fillMaxWidth()) { Text("MANAGE CLOUDPHONES") }
        NoticeCard(notice)
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("BACK") }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF26354A)),
        shape = RoundedCornerShape(12.dp)) {
        Text(text, Modifier.fillMaxWidth().padding(13.dp), color = Color(0xFFFFDDA0), fontSize = 12.sp)
    }
}
