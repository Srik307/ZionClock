package com.example.zionclock.ui.dialogs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.zionclock.R
import com.example.zionclock.databinding.BottomSheetWifiSelectionBinding
import com.example.zionclock.utils.WiFiManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class WiFiSelectionBottomSheet(
    private val onNetworkSelected: (String) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetWifiSelectionBinding? = null
    private val binding get() = _binding!!
    private lateinit var wifiManager: WiFiManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetWifiSelectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        wifiManager = WiFiManager(requireContext())

        // Show loading
        binding.scanningMessage.visibility = View.VISIBLE
        binding.networksList.visibility = View.GONE
        binding.selectButton.isEnabled = false

        // Scan for networks
        lifecycleScope.launch {
            val networks = wifiManager.scanForZionClockNetworks()

            binding.scanningMessage.visibility = View.GONE
            binding.networksList.visibility = View.VISIBLE

            if (networks.isEmpty()) {
                binding.scanningMessage.text = getString(R.string.no_networks_found)
                binding.scanningMessage.visibility = View.VISIBLE
                binding.networksList.visibility = View.GONE
            } else {
                val adapter = ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_list_item_1,
                    networks
                )
                binding.networksList.adapter = adapter

                binding.networksList.setOnItemClickListener { _, _, position, _ ->
                    binding.selectButton.isEnabled = true
                    binding.selectedNetwork.text = networks[position]
                }

                binding.selectButton.setOnClickListener {
                    val selectedNetwork = binding.selectedNetwork.text.toString()
                    if (selectedNetwork.isNotEmpty()) {
                        onNetworkSelected(selectedNetwork)
                        dismiss()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "Please select a network",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
