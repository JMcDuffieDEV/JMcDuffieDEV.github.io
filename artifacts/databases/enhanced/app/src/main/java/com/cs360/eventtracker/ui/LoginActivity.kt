package com.cs360.eventtracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.cs360.eventtracker.R
import com.cs360.eventtracker.container
import com.cs360.eventtracker.data.SessionManager
import com.cs360.eventtracker.databinding.ActivityLoginBinding
import com.cs360.eventtracker.service.AuthResult
import com.cs360.eventtracker.service.AuthService
import com.cs360.eventtracker.service.RegisterResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// login + register screen. the rules (password length, lock-out, hashing) are in
// AuthService. this screen just collects the text and shows the result.
//
// hashing is deliberately slow now, so it runs on a background thread. on the
// main thread it would freeze the screen for the length of every login
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var authService: AuthService
    private lateinit var session: SessionManager
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        session = container.session
        // already logged in from last time so go straight to the events
        if (session.isLoggedIn) {
            openMainScreen()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        authService = container.authService

        binding.buttonToggleMode.setOnClickListener { toggleMode() }
        binding.buttonPrimaryAction.setOnClickListener { submit() }
    }

    override fun onDestroy() {
        super.onDestroy()
        worker.shutdown()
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

        if (isRegisterMode) {
            val confirm = binding.editConfirmPassword.text?.toString().orEmpty()
            if (password != confirm) {
                binding.layoutConfirmPassword.error = getString(R.string.error_passwords_dont_match)
                return
            }
            runInBackground { register(username, password) }
        } else {
            runInBackground { signIn(username, password) }
        }
    }

    // disables the button while working so a second tap can't start a second hash
    private fun runInBackground(work: () -> (() -> Unit)) {
        binding.buttonPrimaryAction.isEnabled = false
        worker.execute {
            val showResult = work()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                binding.buttonPrimaryAction.isEnabled = true
                showResult()
            }
        }
    }

    // runs on the background thread and returns what to do back on the main thread
    private fun signIn(username: String, password: String): () -> Unit =
        when (val result = authService.authenticate(username, password)) {
            is AuthResult.Success -> { { logInAndContinue(result.userId) } }
            // same error for wrong username, wrong password and locked account on
            // purpose. a lockout message would show which usernames exist
            is AuthResult.LockedOut, AuthResult.InvalidCredentials -> { {
                binding.layoutPassword.error = getString(R.string.error_invalid_credentials)
            } }
        }

    private fun register(username: String, password: String): () -> Unit =
        when (val result = authService.register(username, password)) {
            // log them in right after they make the account
            is RegisterResult.Created -> { { logInAndContinue(result.userId) } }
            RegisterResult.UsernameTaken -> { {
                binding.layoutUsername.error = getString(R.string.error_username_taken)
            } }
            RegisterResult.InvalidUsername -> { {
                binding.layoutUsername.error =
                    getString(R.string.error_username_invalid, AuthService.MAX_USERNAME_LENGTH)
            } }
            is RegisterResult.PasswordTooShort -> { {
                binding.layoutPassword.error =
                    getString(R.string.error_password_too_short, result.minLength)
            } }
            is RegisterResult.PasswordTooLong -> { {
                binding.layoutPassword.error =
                    getString(R.string.error_password_too_long, result.maxLength)
            } }
        }

    private fun logInAndContinue(userId: Long) {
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
}
