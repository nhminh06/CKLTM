package com.exam.wayground.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.exam.wayground.R
import com.exam.wayground.data.model.HealthResponse
import com.exam.wayground.data.model.LoginRequest
import com.exam.wayground.data.model.QrSessionPayload
import com.exam.wayground.data.model.UserDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityLoginBinding
import com.exam.wayground.utils.LanServerDiscoverer
import com.exam.wayground.utils.ServerConfigManager
import com.exam.wayground.utils.SessionManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.gson.Gson
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import kotlin.concurrent.thread

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var dialogIpInput: EditText? = null
    private var dialogStatusText: TextView? = null

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents ?: return@registerForActivityResult
        val extractedUrl = try {
            val payload = Gson().fromJson(raw, QrSessionPayload::class.java)
            payload?.serverUrl ?: raw
        } catch (_: Exception) {
            raw
        }

        val saved = RetrofitClient.updateServerUrl(this, extractedUrl)
        if (saved != null) {
            dialogIpInput?.setText(saved.removeSuffix("/"))
            updateServerLabel()
            dialogStatusText?.let { checkHealth(it) }
            Toast.makeText(this, "Đã cập nhật Server: $saved", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "QR không hợp lệ: $raw", Toast.LENGTH_LONG).show()
        }
    }

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchQrScanner()
        else Toast.makeText(this, "Cần quyền Camera để quét mã QR", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SessionManager.getUser(this)?.let { user ->
            navigateByRole(user)
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        updateServerLabel()
        autoDiscoverServerInLan()

        binding.btnConfigServer.setOnClickListener { showServerConfigDialog() }
        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.tvGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun autoDiscoverServerInLan() {
        binding.tvCurrentServer.text = "Đang tự động tìm Server trong mạng Wi-Fi/LAN..."
        thread {
            val foundUrl = LanServerDiscoverer.discoverGatewayUrl()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (foundUrl != null) {
                    val saved = RetrofitClient.updateServerUrl(this, foundUrl)
                    if (saved != null) {
                        binding.tvCurrentServer.text = "Đã tự tìm thấy: ${saved.removeSuffix("/")}"
                    }
                } else {
                    updateServerLabel()
                }
                checkHealth(binding.tvCurrentServer)
            }
        }
    }

    private fun updateServerLabel() {
        binding.tvCurrentServer.text = "Server: ${ServerConfigManager.getBaseUrl(this).removeSuffix("/")}"
    }

    private fun showServerConfigDialog() {
        val view = LayoutInflater.from(this).inflate(android.R.layout.simple_list_item_1, null)
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }

        val etIp = EditText(this).apply {
            hint = "VD: 192.168.1.15 hoặc http://192.168.1.15:8080"
            setText(ServerConfigManager.getBaseUrl(this@LoginActivity).removeSuffix("/"))
        }
        val tvStatus = TextView(this).apply {
            text = "Nhấn Kiểm tra kết nối để xác minh"
            setPadding(0, 16, 0, 16)
        }
        val btnScan = MaterialButton(this).apply {
            text = "Quét QR Server"
            setOnClickListener {
                if (ContextCompat.checkSelfPermission(this@LoginActivity, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    launchQrScanner()
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        }
        val btnCheck = MaterialButton(this).apply {
            text = "Kiểm tra kết nối"
            setOnClickListener {
                val saved = RetrofitClient.updateServerUrl(this@LoginActivity, etIp.text.toString())
                if (saved == null) {
                    tvStatus.text = "URL/IP không hợp lệ!"
                    tvStatus.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                } else {
                    updateServerLabel()
                    checkHealth(tvStatus)
                }
            }
        }

        container.addView(etIp)
        container.addView(tvStatus)
        container.addView(btnScan)
        container.addView(btnCheck)

        dialogIpInput = etIp
        dialogStatusText = tvStatus

        val dialogTitle = "Cấu hình máy chủ NodeQuiz"
        MaterialAlertDialogBuilder(this)
            .setTitle(dialogTitle)
            .setView(container)
            .setPositiveButton("Lưu") { _, _ ->
                RetrofitClient.updateServerUrl(this, etIp.text.toString())
                updateServerLabel()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Quét mã QR chứa địa chỉ Server")
            setBeepEnabled(true)
            setOrientationLocked(false)
        }
        qrLauncher.launch(options)
    }

    private fun checkHealth(statusView: TextView) {
        statusView.text = "Đang kiểm tra..."
        RetrofitClient.getApi(this).health().enqueue(object : Callback<HealthResponse> {
            override fun onResponse(call: Call<HealthResponse>, response: Response<HealthResponse>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    if (body.rmiConnected) {
                        statusView.text = "Đã kết nối máy chủ NodeQuiz"
                        statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_success))
                    } else {
                        statusView.text = "Máy chủ dữ liệu chưa sẵn sàng!"
                        statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                    }
                } else {
                    statusView.text = "Lỗi HTTP ${response.code()}"
                    statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                }
            }

            override fun onFailure(call: Call<HealthResponse>, t: Throwable) {
                statusView.text = "Không kết nối được: ${t.localizedMessage}"
                statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
            }
        })
    }

    private fun attemptLogin() {
        val username = binding.etUsername.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString()?.trim().orEmpty()
        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tên đăng nhập và mật khẩu", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnLogin.isEnabled = false
        RetrofitClient.getApi(this).login(LoginRequest(username, password))
            .enqueue(object : Callback<UserDTO> {
                override fun onResponse(call: Call<UserDTO>, response: Response<UserDTO>) {
                    binding.btnLogin.isEnabled = true
                    val user = response.body()
                    if (response.isSuccessful && user != null) {
                        SessionManager.saveUser(this@LoginActivity, user)
                        navigateByRole(user)
                    } else {
                        Toast.makeText(this@LoginActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<UserDTO>, t: Throwable) {
                    binding.btnLogin.isEnabled = true
                    Toast.makeText(this@LoginActivity, "Lỗi mạng: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }

    private fun navigateByRole(user: UserDTO) {
        val target = if ("TEACHER".equals(user.role, ignoreCase = true)) {
            TeacherDashboardActivity::class.java
        } else {
            StudentHomeActivity::class.java
        }
        startActivity(Intent(this, target))
        finish()
    }
}
