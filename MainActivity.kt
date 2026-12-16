package com.emcq.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val API = "https://gnbvzxeurqdrdujotbbx.supabase.co/functions/v1/emcq-api/"
private const val API_KEY = "sb_publishable_NjX6dAIUJzslHPQkMMSl6Q_ES3nZTbm"
private val Navy = Color(0xFF172554)
private val Bg = Color(0xFFF5F7FB)
private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val master = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        val prefs = EncryptedSharedPreferences.create(this, "emcq_secure", master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        setContent { EMcqApp(prefs.getString("token", null), { token ->
            if (token == null) prefs.edit().remove("token").apply() else prefs.edit().putString("token", token).apply()
        }) }
    }
}

private data class Exam(val id:String, val title:String, val subject:String, val starts:String, val ends:String, val duration:Int, val policy:String, val count:Int, val attempts:Int, val latestAttempt:String?)
private data class ResultRow(val id:String, val title:String, val subject:String, val score:String, val submitted:String)

private suspend fun api(path:String, method:String="GET", token:String?=null, body:JSONObject?=null): JSONObject = withContext(Dispatchers.IO) {
    val builder = Request.Builder().url(API + path).addHeader("apikey", API_KEY).addHeader("Accept","application/json")
    if (token != null) builder.addHeader("Authorization","Bearer $token")
    if (body != null) builder.addHeader("Content-Type","application/json")
    val requestBody = body?.toString()?.toRequestBody("application/json".toMediaType())
    when(method) { "POST" -> builder.post(requestBody ?: "{}".toRequestBody("application/json".toMediaType())); "PATCH" -> builder.patch(requestBody!!); "DELETE" -> builder.delete(); else -> builder.get() }
    http.newCall(builder.build()).execute().use { response ->
        val raw = response.body?.string().orEmpty()
        val json = try { JSONObject(raw) } catch (_:Exception) { JSONObject().put("error", raw.ifBlank { "Unexpected server response" }) }
        if (!response.isSuccessful) throw IllegalStateException(json.optString("error", "Request failed (${response.code})"))
        json
    }
}

@Composable
private fun EMcqApp(initialToken:String?, saveToken:(String?)->Unit) {
    var token by remember { mutableStateOf(initialToken) }
    var page by remember { mutableStateOf(if (initialToken == null) "login" else "home") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var reg by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var exams by remember { mutableStateOf(listOf<Exam>()) }
    var results by remember { mutableStateOf(listOf<ResultRow>()) }
    val scope = rememberCoroutineScope()

    suspend fun loadHome() {
        val t = token ?: return
        val data = api("exams", token=t).optJSONArray("exams") ?: JSONArray()
        exams = (0 until data.length()).map { i ->
            val e=data.getJSONObject(i); Exam(e.optString("id"),e.optString("title"),e.optString("subject"),
                e.optString("starts_at"),e.optString("ends_at"),e.optInt("duration_minutes"),
                e.optString("attempt_policy","unlimited"),e.optInt("question_count"),e.optInt("student_attempts_count"),e.optString("latest_attempt_id").takeIf{it.isNotBlank() && it!="null"})
        }
    }
    suspend fun loadResults() {
        val data=api("student-results",token=token).optJSONArray("results") ?: JSONArray()
        results=(0 until data.length()).map { i -> val r=data.getJSONObject(i); val ex=r.optJSONObject("exams") ?: JSONObject()
            ResultRow(r.optString("id"),ex.optString("title","Exam"),ex.optString("subject"),r.optString("score"),r.optString("submitted_at")) }
    }
    MaterialTheme(colorScheme = lightColorScheme(primary=Navy, background=Bg)) {
        Surface(Modifier.fillMaxSize(), color=Bg) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                    Column { Text("E-MCQ", style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold, color=Navy); Text("Excellence in learning", color=Color.Gray) }
                    if (token != null) TextButton(onClick={ token=null; saveToken(null); page="login"; message="" }) { Text("Sign out") }
                }
                Spacer(Modifier.height(18.dp))
                if (message.isNotBlank()) { Text(message, color=if(message.startsWith("✓")) Color(0xFF16803D) else MaterialTheme.colorScheme.error); Spacer(Modifier.height(10.dp)) }
                when(page) {
                    "login" -> {
                        Text("Student login", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.SemiBold)
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(reg,{reg=it.filter(Char::isDigit).take(8)},label={Text("8-digit registration number")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(password,{password=it},label={Text("Password")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),singleLine=true)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick={ scope.launch { busy=true; message=""; try { val r=api("student-login","POST",body=JSONObject().put("registration_number",reg).put("password",password)); token=r.getString("token"); saveToken(token); page="home"; loadHome() } catch(e:Exception){message=e.message ?: "Login failed"}; busy=false } },enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text(if(busy)"Signing in…" else "Sign in") }
                        Spacer(Modifier.height(10.dp))
                        Text("New student? Create an account on the E-MCQ website, then sign in here.", color=Color.Gray)
                        TextButton(onClick={page="teacher"}) { Text("Teacher panel") }
                    }
                    "teacher" -> {
                        Text("Teacher panel",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold)
                        Text("Teacher management remains on the existing website.")
                        Spacer(Modifier.height(12.dp))
                        Button(onClick={page="teacherWeb"}) { Text("Open teacher website") }
                        TextButton(onClick={page="login"}) { Text("Back") }
                    }
                    "teacherWeb" -> {
                        Text("Open the teacher panel in your browser: https://headless-gqvgbhzqjic-dmv39561-1408-wix-site-host.com/")
                        TextButton(onClick={page="teacher"}) { Text("Back") }
                    }
                    "home" -> {
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(onClick={scope.launch { busy=true; try{loadHome();message=""}catch(e:Exception){message=e.message ?: "Could not load exams"};busy=false }}) { Text("Live exams") }
                            OutlinedButton(onClick={scope.launch { busy=true; try{loadResults();page="results";message=""}catch(e:Exception){message=e.message ?: "Could not load results"};busy=false }}) { Text("Results") }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Live exams",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        if(exams.isEmpty()) Text("No live exams are available for your class.",color=Color.Gray)
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            items(exams) { exam ->
                                Card(shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Color.White),modifier=Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text(exam.title,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                                        Text("${exam.subject} • ${exam.count} questions • ${exam.duration} min",color=Color.Gray)
                                        Text("Attempts: ${exam.policy} • Taken: ${exam.attempts}",color=Color.Gray)
                                        Spacer(Modifier.height(8.dp))
                                        if(exam.policy=="once" && exam.attempts>0) {
                                            OutlinedButton(onClick={ message="Open your results to review this exam." ; scope.launch { try { loadResults();page="results" } catch(e:Exception){message=e.message ?: "Unable to load results"} } }) { Text("View result") }
                                        } else Button(onClick={message="Exam taking screen will be enabled in the next implementation stage."}) { Text("Attend exam") }
                                    }
                                }
                            }
                        }
                    }
                    "results" -> {
                        Text("Exam results",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        TextButton(onClick={page="home"}) { Text("Back to live exams") }
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            items(results) { r -> Card(colors=CardDefaults.cardColors(containerColor=Color.White),modifier=Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) { Text(r.title,fontWeight=FontWeight.Bold); Text("${r.subject} • Score: ${r.score}") ; Text(r.submitted,color=Color.Gray) }
                            } }
                        }
                    }
                }
            }
        }
    }
}
