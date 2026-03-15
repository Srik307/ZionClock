package com.example.zionclock.ui.configure

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import android.content.pm.PackageManager
import com.example.zionclock.R
import com.example.zionclock.databinding.FragmentConfigureBinding
import com.example.zionclock.utils.WiFiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ConfigureFragment : Fragment() {

    private var _binding: FragmentConfigureBinding? = null
    private val binding get() = _binding!!
    private lateinit var configViewModel: ConfigureViewModel
    private lateinit var wifiManager: WiFiManager

    private val requestLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        android.util.Log.d("ConfigureFragment", "Permission results: $permissions")
        val allGranted = permissions.values.all { it }
        android.util.Log.d("ConfigureFragment", "All permissions granted: $allGranted")

        if (allGranted) {
            performLocationDetection()
        } else {
            Toast.makeText(
                requireContext(),
                "Location permissions are required to detect your location",
                Toast.LENGTH_SHORT
            ).show()
            binding.detectLocationBtn.isEnabled = true
            binding.detectLocationBtn.text = "Detect"
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        configViewModel = ViewModelProvider(this).get(ConfigureViewModel::class.java)
        _binding = FragmentConfigureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        wifiManager = WiFiManager(requireContext())

        // Fetch available WiFi networks
        lifecycleScope.launch {
            val networks = withContext(Dispatchers.Default) {
                wifiManager.scanForZionClockNetworks()
                Thread.sleep(2000)
                wifiManager.getAvailableNetworks()
            }

            val ssidAdapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_item,
                networks
            )
            ssidAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.ssidInput.adapter = ssidAdapter
        }

        // Fetch current location
        lifecycleScope.launch {
            val location = configViewModel.fetchLocation(requireContext())
            if (location != null) {
                binding.latitudeValue.text = String.format("%.4f", location.first)
                binding.longitudeValue.text = String.format("%.4f", location.second)
            }
        }

        // Detect location button click listener
        binding.detectLocationBtn.setOnClickListener {
            requestLocationPermissionsAndDetect()
        }

        // Save button click listener
        binding.saveButton.setOnClickListener {
            val ssid = binding.ssidInput.selectedItem?.toString()?.trim() ?: ""
            val password = binding.passwordInput.text.toString().trim()
            val city = binding.cityInput.text.toString().trim()
            val lat = binding.latitudeValue.text.toString().toDoubleOrNull() ?: 0.0
            val lon = binding.longitudeValue.text.toString().toDoubleOrNull() ?: 0.0

            if (ssid.isEmpty()) {
                Toast.makeText(requireContext(), "Please select a WiFi network", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (city.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter city name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.saveButton.isEnabled = false
            binding.progressBar.visibility = View.VISIBLE

            lifecycleScope.launch {
                configViewModel.sendConfiguration(ssid, password, city, lat, lon)
                    .onSuccess {
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.device_added_successfully),
                            Toast.LENGTH_SHORT
                        ).show()
                        // Navigate back to home
                        findNavController().navigateUp()
                    }
                    .onFailure {
                        Toast.makeText(
                            requireContext(),
                            "Error: ${it.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                        binding.saveButton.isEnabled = true
                        binding.progressBar.visibility = View.GONE
                    }
            }
        }
    }

    private fun requestLocationPermissionsAndDetect() {
        android.util.Log.d("ConfigureFragment", "Detect button clicked - requesting permissions")

        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        // Check current permission status before requesting
        val fineGranted = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        android.util.Log.d("ConfigureFragment", "Current permission status - FINE: $fineGranted, COARSE: $coarseGranted")

        if (fineGranted && coarseGranted) {
            android.util.Log.d("ConfigureFragment", "Permissions already granted, proceeding directly to detection")
            Toast.makeText(requireContext(), "Permissions already granted, detecting location...", Toast.LENGTH_SHORT).show()
            performLocationDetection()
        } else {
            android.util.Log.d("ConfigureFragment", "Launching permission request dialog for: ${permissions.toList()}")
            requestLocationPermissionLauncher.launch(permissions)
        }
    }

    private fun performLocationDetection() {
        android.util.Log.d("ConfigureFragment", "performLocationDetection started")
        binding.detectLocationBtn.isEnabled = false
        binding.detectLocationBtn.text = "Detecting..."

        lifecycleScope.launch {
            android.util.Log.d("ConfigureFragment", "Calling fetchLocation...")
            val location = configViewModel.fetchLocation(requireContext())
            android.util.Log.d("ConfigureFragment", "Location result: $location")

            if (location != null && (location.first != 0.0 || location.second != 0.0)) {
                android.util.Log.d("ConfigureFragment", "Valid location received: ${location.first}, ${location.second}")
                binding.latitudeValue.text = String.format("%.4f", location.first)
                binding.longitudeValue.text = String.format("%.4f", location.second)
                Toast.makeText(
                    requireContext(),
                    "Location detected successfully",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                android.util.Log.w("ConfigureFragment", "Location is null or zero: $location")
                Toast.makeText(
                    requireContext(),
                    "Failed to detect location. Make sure location services are enabled.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            binding.detectLocationBtn.isEnabled = true
            binding.detectLocationBtn.text = "Detect"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
