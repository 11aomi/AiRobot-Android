package com.example.presentation.voice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.presentation.databinding.FragmentVoiceAssistantBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@AndroidEntryPoint
class VoiceAssistantFragment : Fragment() {

    private var _binding: FragmentVoiceAssistantBinding? = null
    private val binding get() = _binding!!
    
    private val viewModel: VoiceAssistantViewModel by viewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            startVoiceRecognition()
        } else {
            Toast.makeText(
                requireContext(),
                "需要录音权限才能使用语音助手",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentVoiceAssistantBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        observeState()
        checkPermissionAndStart()
    }

    private fun setupUI() {
        binding.btnStartListening.setOnClickListener {
            checkPermissionAndStart()
        }

        binding.btnStopListening.setOnClickListener {
            stopVoiceRecognition()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                updateUI(state)
            }
        }
    }

    private fun updateUI(state: VoiceAssistantUIState) {
        when (state) {
            is VoiceAssistantUIState.Initial -> {
                binding.tvStatus.text = "初始化中..."
                binding.btnStartListening.isEnabled = false
                binding.btnStopListening.isEnabled = false
            }
            is VoiceAssistantUIState.Idle -> {
                binding.tvStatus.text = state.message
                binding.btnStartListening.isEnabled = true
                binding.btnStopListening.isEnabled = false
            }
            is VoiceAssistantUIState.Awakened -> {
                binding.tvStatus.text = state.message
                binding.btnStartListening.isEnabled = false
                binding.btnStopListening.isEnabled = true
            }
            is VoiceAssistantUIState.Listening -> {
                binding.tvStatus.text = state.message
                binding.btnStartListening.isEnabled = false
                binding.btnStopListening.isEnabled = true
            }
            is VoiceAssistantUIState.Processing -> {
                binding.tvStatus.text = state.message
                binding.btnStartListening.isEnabled = false
                binding.btnStopListening.isEnabled = true
            }
            is VoiceAssistantUIState.Speaking -> {
                binding.tvStatus.text = state.message
                binding.btnStartListening.isEnabled = false
                binding.btnStopListening.isEnabled = true
            }
            is VoiceAssistantUIState.Success -> {
                binding.tvStatus.text = state.response
                binding.btnStartListening.isEnabled = true
                binding.btnStopListening.isEnabled = false
            }
            is VoiceAssistantUIState.Error -> {
                binding.tvStatus.text = "错误：${state.message}"
                binding.btnStartListening.isEnabled = true
                binding.btnStopListening.isEnabled = false
                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkPermissionAndStart() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED -> {
                startVoiceRecognition()
            }
            shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) -> {
                Toast.makeText(
                    requireContext(),
                    "需要录音权限才能使用语音助手",
                    Toast.LENGTH_SHORT
                ).show()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private fun startVoiceRecognition() {
        viewModel.startListening()
    }

    private fun stopVoiceRecognition() {
        viewModel.stopListening()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}