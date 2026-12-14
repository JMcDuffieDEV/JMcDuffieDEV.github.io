package com.cs360.eventtracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.cs360.eventtracker.R
import com.cs360.eventtracker.data.DatabaseHelper
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.data.UserRepository
import com.cs360.eventtracker.databinding.ActivityLoginBinding

// login + register screen. signing in checks the username/password against
// the users table, and Create Account mode saves a new user to that table
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var userRepository: UserRepository
    private lateinit var session: SessionManager
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        session = SessionManager(this)
        // already logged in from last time so go straight to the events
        if (session.isLoggedIn) {
            openMainScreen()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        userRepository = UserRepository(DatabaseHelper(this))

        binding.buttonToggleMode.setOnClickListener { toggleMode() }
        binding.buttonPrimaryAction.setOnClickListener { submit() }
    }

    private fun submit() {
        clearErrors()
        val username = binding.editUsername.text?.toString().orEmpty().trim()
        val password = binding.editPassword.text?.toString().orEmpty()

        if (username.isEmpty()) {
            binding.layoutUsername.error = getString(R.string.error_username_required)
            return
        }
        if (password.isEmpty()) {
            binding.layoutPassword.error = getString(R.string.error_password_required)
            return
        }

        if (isRegisterMode) register(username, password) else signIn(username, password)
    }

    private fun signIn(username: String, password: String) {
        val userId = userRepository.authenticate(username, password)
        if (userId == null) {
            // same error for wrong username or wrong password on purpose
            binding.layoutPassword.error = getString(R.string.error_invalid_credentials)
            return
        }
        session.logIn(userId)
        openMainScreen()
    }

    private fun register(username: String, password: String) {
        if (password.length < MIN_PASSWORD_LENGTH) {
            binding.layoutPassword.error = getString(R.string.error_password_too_short, MIN_PASSWORD_LENGTH)
            return
        }
        if (password != binding.editConfirmPassword.text?.toString().orEmpty()) {
            binding.layoutConfirmPassword.error = getString(R.string.error_passwords_dont_match)
            return
        }

        val userId = userRepository.createUser(username, password)
        if (userId == null) {
            binding.layoutUsername.error = getString(R.string.error_username_taken)
            return
        }
        // log them in right after they make the account
        session.logIn(userId)
        openMainScreen()
    }

    private fun openMainScreen() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun clearErrors() {
        binding.layoutUsername.error = null
        binding.layoutPassword.error = null
        binding.layoutConfirmPassword.error = null
    }

    private fun toggleMode() {
        isRegisterMode = !isRegisterMode
        clearErrors()

        binding.layoutConfirmPassword.visibility = if (isRegisterMode) View.VISIBLE else View.GONE

        val formTitle = if (isRegisterMode) R.string.action_create_account else R.string.action_sign_in
        binding.textFormHeadline.setText(formTitle)
        binding.buttonPrimaryAction.setText(formTitle)

        binding.textTogglePrompt.setText(
            if (isRegisterMode) R.string.prompt_have_account else R.string.prompt_new_here
        )
        binding.buttonToggleMode.setText(
            if (isRegisterMode) R.string.action_signin_toggle else R.string.action_register_toggle
        )
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 4
    }
}
