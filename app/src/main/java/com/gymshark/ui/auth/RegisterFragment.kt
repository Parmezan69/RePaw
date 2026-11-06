package com.gymshark.ui.auth

import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.gymshark.R
import com.gymshark.databinding.FragmentRegisterBinding
import com.gymshark.utils.BaseFragment
import com.gymshark.utils.visibleIf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.koin.androidx.viewmodel.ext.android.viewModel

class RegisterFragment : BaseFragment<FragmentRegisterBinding>(FragmentRegisterBinding::inflate) {
    private val vm: AuthViewModel by viewModel()
    private lateinit var googleSignInClient: GoogleSignInClient

    private val googleSignInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.result
                signInWithGoogleToFirebase(account)
            } catch (e: Exception) {
                showError(e.message ?: getString(R.string.auth_error_google_failed))
                vm.loading.value = false
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.tvAuthTitle, true)
        binding.btnGoogleSignIn.setSize(com.google.android.gms.common.SignInButton.SIZE_WIDE)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(requireContext(), gso)

        binding.btnRegister.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPass.text.toString()

            if (email.isEmpty() || pass.length < 6) {
                showError(getString(R.string.email_6))
                return@setOnClickListener
            }

            vm.register(email, pass)
        }

        binding.btnGoogleSignIn.setOnClickListener {
            vm.loading.value = true
            googleSignInLauncher.launch(googleSignInClient.signInIntent)
        }

        binding.tvToLogin.setOnClickListener {
            findNavController().navigate(R.id.loginFragment)
        }

        vm.loading.observe(viewLifecycleOwner) { isLoading ->
            binding.progress.visibleIf(isLoading)
            binding.btnRegister.isEnabled = !isLoading
            binding.etEmail.isEnabled = !isLoading
            binding.etPass.isEnabled = !isLoading
            binding.btnRegister.text = if (isLoading) "Please wait…" else getString(R.string.auth_register)
            binding.btnGoogleSignIn.isEnabled = !isLoading
            binding.tvToLogin.isEnabled = !isLoading
        }
        vm.error.observe(viewLifecycleOwner) { message ->
            binding.tvError.text = message.orEmpty()
            binding.tvError.visibleIf(!message.isNullOrBlank())
        }
        vm.loggedIn.observe(viewLifecycleOwner) { if (it == true) goHome() }
    }

    private fun signInWithGoogleToFirebase(account: GoogleSignInAccount?) {
        if (account == null) {
            showError(getString(R.string.auth_error_google_failed))
            vm.loading.value = false
            return
        }
        val credential = GoogleAuthProvider.getCredential(account.idToken, null)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val result = FirebaseAuth.getInstance().signInWithCredential(credential).await()
                val uid = result.user?.uid ?: error("Google Sign-In: no UID returned")
                val email = result.user?.email ?: ""
                vm.handleGoogleSignIn(uid, email)
            } catch (e: Exception) {
                showError(e.message ?: getString(R.string.auth_error_google_failed))
                vm.loading.value = false
            }
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibleIf(message.isNotBlank())
    }

    private fun goHome() {
        startActivity(
            android.content.Intent(requireContext(), com.gymshark.ui.home.HomeActivity::class.java)
                .addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                            android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                )
        )
        requireActivity().finish()
    }
}
