package com.exam.wayground.ui

import android.os.Bundle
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

        binding.btnRegister.setOnClickListener { attemptRegister() }
        binding.btnBackLogin.setOnClickListener { finish() }
    }

    private fun attemptRegister() {
        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val username = binding.etUsername.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString()?.trim().orEmpty()
        val role = if (binding.toggleRole.checkedButtonId == R.id.btnRoleTeacher) "TEACHER" else "STUDENT"

        if (fullName.isEmpty() || username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnRegister.isEnabled = false
        RetrofitClient.getApi(this).register(RegisterRequest(username, password, fullName, role))
            .enqueue(object : Callback<UserDTO> {
                override fun onResponse(call: Call<UserDTO>, response: Response<UserDTO>) {
                    binding.btnRegister.isEnabled = true
                    if (response.isSuccessful) {
                        Toast.makeText(this@RegisterActivity, "Đăng ký thành công! Hãy đăng nhập.", Toast.LENGTH_LONG).show()
                        finish()
                    } else {
                        Toast.makeText(this@RegisterActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<UserDTO>, t: Throwable) {
                    binding.btnRegister.isEnabled = true
                    Toast.makeText(this@RegisterActivity, "Lỗi mạng: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }
}
