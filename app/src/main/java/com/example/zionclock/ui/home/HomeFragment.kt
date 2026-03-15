package com.example.zionclock.ui.home

import android.Manifest
import android.os.Build
import android.widget.Toast
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.activity.result.contract.ActivityResultContracts
import com.example.zionclock.databinding.FragmentHomeBinding
import com.example.zionclock.ui.dialogs.WiFiSelectionBottomSheet
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var homeViewModel: HomeViewModel
    private lateinit var deviceAdapter: DeviceAdapter

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            // All permissions granted, proceed with WiFi scan
            openWiFiSelectionDialog()
        } else {
            Toast.makeText(
                requireContext(),
                "WiFi and location permissions are required to scan for networks",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        homeViewModel = ViewModelProvider(this).get(HomeViewModel::class.java)
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.devicesList.layoutManager = LinearLayoutManager(requireContext())

        // Observe devices list
        lifecycleScope.launch {
            homeViewModel.devices.collect { devices ->
                if (devices.isEmpty()) {
                    binding.noDevicesMessage.visibility = View.VISIBLE
                    binding.devicesList.visibility = View.GONE
                } else {
                    binding.noDevicesMessage.visibility = View.GONE
                    binding.devicesList.visibility = View.VISIBLE
                    deviceAdapter = DeviceAdapter(devices) { device ->
                        // Handle device click - can be used for viewing details or reconfiguring
                    }
                    binding.devicesList.adapter = deviceAdapter
                }
            }
        }

        // Add device button click listener - request permissions and show WiFi selection dialog
        binding.addDeviceBtn.setOnClickListener {
            requestPermissionsAndScanWiFi()
        }
    }

    private fun requestPermissionsAndScanWiFi() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        // Android 13 (API 33) requires NEARBY_WIFI_DEVICES for WiFi scanning
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }

        requestPermissionLauncher.launch(permissions.toTypedArray())
    }

    private fun openWiFiSelectionDialog() {
        val wifiSelectionDialog = WiFiSelectionBottomSheet { selectedNetwork ->
            // After network selection, navigate to configure page
            findNavController().navigate(com.example.zionclock.R.id.action_nav_home_to_configure)
        }
        wifiSelectionDialog.show(childFragmentManager, "WiFiSelection")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}



