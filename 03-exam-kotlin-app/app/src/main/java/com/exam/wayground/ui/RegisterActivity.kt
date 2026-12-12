package com.exam.wayground.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.exam.wayground.R
import com.exam.wayground.data.model.RegisterRequest
import com.exam.wayground.data.model.UserDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityRegisterBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toggleRole.check(R.id.btnRoleStudent)

        val clearErrorWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilFullName.error = null
                binding.tilUsername.error = null
                binding.tilPassword.error = null
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        binding.etFullName.addTextChangedListener(clearErrorWatcher)
        binding.etUsername.addTextChangedListener(clearErrorWatcher)
        binding.etPassword.addTextChangedListener(clearErrorWatcher)

        binding.btnRegister.setOnClickListener { attemptRegister() }
        binding.btnBackLogin.setOnClickListener { finish() }
        binding.btnTopBackRegister.setOnClickListener { finish() }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                attemptRegister()
                true
            } else {
                false
            }
        }
    }

    private fun attemptRegister() {
        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val username = binding.etUsername.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString()?.trim().orEmpty()
        val role = if (binding.toggleRole.checkedButtonId == R.id.btnRoleTeacher) "TEACHER" else "STUDENT"

        var hasError = false
        if (fullName.isEmpty()) {
            binding.tilFullName.error = "Vui lòng nhập họ và tên"
            hasError = true
        }
        if (username.isEmpty()) {
            binding.tilUsername.error = "Vui lòng nhập tên đăng nhập"
            hasError = true
        }
        if (password.isEmpty()) {
            binding.tilPassword.error = "Vui lòng nhập mật khẩu"
            hasError = true
        }
        if (hasError) return

        binding.btnRegister.isEnabled = false
        binding.btnRegister.text = "Đang đăng ký…"
        RetrofitClient.getApi(this).register(RegisterRequest(username, password, fullName, role))
            .enqueue(object : Callback<UserDTO> {
                override fun onResponse(call: Call<UserDTO>, response: Response<UserDTO>) {
                    if (isDestroyed || isFinishing) return
                    binding.btnRegister.isEnabled = true
                    binding.btnRegister.text = "Đăng ký"
                    if (response.isSuccessful) {
                        Toast.makeText(this@RegisterActivity, "Đăng ký thành công! Hãy đăng nhập.", Toast.LENGTH_LONG).show()
                        finish()
                    } else {
                        Toast.makeText(this@RegisterActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<UserDTO>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.btnRegister.isEnabled = true
                    binding.btnRegister.text = "Đăng ký"
                    Toast.makeText(this@RegisterActivity, "Lỗi mạng: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }
}
