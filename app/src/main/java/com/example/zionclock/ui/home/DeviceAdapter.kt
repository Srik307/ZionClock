package com.example.zionclock.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.zionclock.data.Device
import com.example.zionclock.databinding.ItemDeviceBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceAdapter(
    private val devices: List<Device>,
    private val onItemClick: (Device) -> Unit
) : RecyclerView.Adapter<DeviceAdapter.DeviceViewHolder>() {

    class DeviceViewHolder(
        private val binding: ItemDeviceBinding,
        private val onItemClick: (Device) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(device: Device) {
            binding.deviceName.text = "Network: ${device.ssid}"
            binding.deviceCity.text = "City: ${device.city}"
            binding.deviceCoordinates.text =
                "Lat: ${String.format("%.4f", device.latitude)}, Lon: ${String.format("%.4f", device.longitude)}"

            val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
            binding.deviceTime.text = "Added: ${dateFormat.format(Date(device.timestamp))}"

            binding.root.setOnClickListener {
                onItemClick(device)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val binding = ItemDeviceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DeviceViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        holder.bind(devices[position])
    }

    override fun getItemCount(): Int = devices.size
}
