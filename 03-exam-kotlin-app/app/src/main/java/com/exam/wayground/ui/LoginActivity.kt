package com.exam.wayground.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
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
import com.exam.wayground.databinding.DialogServerConfigBinding
import com.exam.wayground.utils.LanServerDiscoverer
import com.exam.wayground.utils.ServerConfigManager
import com.exam.wayground.utils.SessionManager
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
            checkHealth(binding.tvCurrentServer, updateDot = true)
            dialogStatusText?.let { checkHealth(it, updateDot = false) }
            Toast.makeText(this, "Đã cập nhật máy chủ: ${saved.removeSuffix("/")}", Toast.LENGTH_SHORT).show()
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

        binding.cardServerStatus.setOnClickListener { showServerConfigDialog() }
        binding.btnConfigServer.setOnClickListener { showServerConfigDialog() }
        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.tvGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }

        val clearErrorWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilUsername.error = null
                binding.tilPassword.error = null
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        binding.etUsername.addTextChangedListener(clearErrorWatcher)
        binding.etPassword.addTextChangedListener(clearErrorWatcher)
    }

    private fun setStatusDotColor(colorRes: Int) {
        val color = ContextCompat.getColor(this, colorRes)
        binding.viewStatusDot.backgroundTintList = ColorStateList.valueOf(color)
    }

    private fun autoDiscoverServerInLan() {
        setStatusDotColor(R.color.primary_purple)
        binding.tvCurrentServer.text = "Đang tìm máy chủ trong mạng LAN…"
        binding.tvCurrentServer.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        thread {
            val foundUrl = LanServerDiscoverer.discoverGatewayUrl()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (foundUrl != null) {
                    val saved = RetrofitClient.updateServerUrl(this, foundUrl)
                    if (saved != null) {
                        binding.tvCurrentServer.text = "Đã tìm thấy: ${saved.removeSuffix("/")}"
                    }
                } else {
                    updateServerLabel()
                }
                checkHealth(binding.tvCurrentServer, updateDot = true)
            }
        }
    }

    private fun updateServerLabel() {
        binding.tvCurrentServer.text = "Máy chủ: ${ServerConfigManager.getBaseUrl(this).removeSuffix("/")}"
    }

    private fun showServerConfigDialog() {
        val dialogBinding = DialogServerConfigBinding.inflate(layoutInflater)
        dialogBinding.etServerUrl.setText(ServerConfigManager.getBaseUrl(this).removeSuffix("/"))

        dialogBinding.btnDialogScanQr.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                launchQrScanner()
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        dialogBinding.btnDialogCheck.setOnClickListener {
            val input = dialogBinding.etServerUrl.text?.toString().orEmpty()
            val saved = RetrofitClient.updateServerUrl(this, input)
            if (saved == null) {
                dialogBinding.tilServerUrl.error = "URL hoặc IP không hợp lệ"
                dialogBinding.tvDialogServerStatus.text = "Vui lòng kiểm tra lại định dạng địa chỉ"
                dialogBinding.tvDialogServerStatus.setTextColor(ContextCompat.getColor(this, R.color.status_error))
            } else {
                dialogBinding.tilServerUrl.error = null
                updateServerLabel()
                checkHealth(dialogBinding.tvDialogServerStatus, updateDot = false)
                checkHealth(binding.tvCurrentServer, updateDot = true)
            }
        }

        dialogIpInput = dialogBinding.etServerUrl
        dialogStatusText = dialogBinding.tvDialogServerStatus

        MaterialAlertDialogBuilder(this)
            .setTitle("Kết nối máy chủ NodeQuiz")
            .setView(dialogBinding.root)
            .setPositiveButton("Lưu") { _, _ ->
                val saved = RetrofitClient.updateServerUrl(this, dialogBinding.etServerUrl.text?.toString().orEmpty())
                if (saved != null) {
                    updateServerLabel()
                    checkHealth(binding.tvCurrentServer, updateDot = true)
                } else {
                    Toast.makeText(this, "Địa chỉ máy chủ không hợp lệ", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Đóng", null)
            .setOnDismissListener {
                dialogIpInput = null
                dialogStatusText = null
            }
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

    private fun checkHealth(statusView: TextView, updateDot: Boolean) {
        statusView.text = "Đang kiểm tra kết nối…"
        statusView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        if (updateDot) setStatusDotColor(R.color.primary_purple)

        RetrofitClient.getApi(this).health().enqueue(object : Callback<HealthResponse> {
            override fun onResponse(call: Call<HealthResponse>, response: Response<HealthResponse>) {
                if (isFinishing || isDestroyed) return
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    if (body.rmiConnected) {
                        statusView.text = "Đã kết nối máy chủ NodeQuiz"
                        statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_success))
                        if (updateDot) setStatusDotColor(R.color.status_success)
                    } else {
                        statusView.text = "Máy chủ dữ liệu chưa sẵn sàng"
                        statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                        if (updateDot) setStatusDotColor(R.color.status_error)
                    }
                } else {
                    statusView.text = "Máy chủ lỗi (HTTP ${response.code()})"
                    statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                    if (updateDot) setStatusDotColor(R.color.status_error)
                }
            }

            override fun onFailure(call: Call<HealthResponse>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                statusView.text = "Chưa kết nối được máy chủ"
                statusView.setTextColor(ContextCompat.getColor(this@LoginActivity, R.color.status_error))
                if (updateDot) setStatusDotColor(R.color.status_error)
            }
        })
    }

    private fun attemptLogin() {
        val username = binding.etUsername.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString()?.trim().orEmpty()
        var hasError = false
        if (username.isEmpty()) {
            binding.tilUsername.error = "Vui lòng nhập tên đăng nhập"
            hasError = true
        }
        if (password.isEmpty()) {
            binding.tilPassword.error = "Vui lòng nhập mật khẩu"
            hasError = true
        }
        if (hasError) return

        binding.btnLogin.isEnabled = false
        binding.btnLogin.text = "Đang đăng nhập…"
        RetrofitClient.getApi(this).login(LoginRequest(username, password))
            .enqueue(object : Callback<UserDTO> {
                override fun onResponse(call: Call<UserDTO>, response: Response<UserDTO>) {
                    if (isDestroyed || isFinishing) return
                    binding.btnLogin.isEnabled = true
                    binding.btnLogin.text = "Đăng nhập"
                    val user = response.body()
                    if (response.isSuccessful && user != null) {
                        SessionManager.saveUser(this@LoginActivity, user)
                        navigateByRole(user)
                    } else {
                        binding.tilPassword.error = RetrofitClient.parseError(response)
                    }
                }

                override fun onFailure(call: Call<UserDTO>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.btnLogin.isEnabled = true
                    binding.btnLogin.text = "Đăng nhập"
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
