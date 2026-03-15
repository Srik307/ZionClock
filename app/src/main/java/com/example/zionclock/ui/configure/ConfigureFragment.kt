package com.example.zionclock.ui.configure

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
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
                android.R.layout.simple_dropdown_item_1line,
                networks
            )
            binding.ssidInput.setAdapter(ssidAdapter)
        }

        // Fetch current location
        lifecycleScope.launch {
            val location = configViewModel.fetchLocation(requireContext())
            if (location != null) {
                binding.latitudeValue.text = String.format("%.4f", location.first)
                binding.longitudeValue.text = String.format("%.4f", location.second)
            }
        }

        // Save button click listener
        binding.saveButton.setOnClickListener {
            val ssid = binding.ssidInput.text.toString().trim()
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
