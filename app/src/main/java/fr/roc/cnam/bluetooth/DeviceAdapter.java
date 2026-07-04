package fr.roc.cnam.bluetooth;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class DeviceAdapter extends RecyclerView.Adapter<DeviceAdapter.ViewHolder> {
    private final List<DeviceModel> devices;
    Context context;

    private final OnDeviceClickListener listener;

    public DeviceAdapter(MainActivity mainActivity, List<DeviceModel> devices, OnDeviceClickListener listener) {
        this.context = mainActivity;
        this.devices = devices;
        this.listener = listener;
    }

    // Interface pour gérer le clic sur un appareil
    public interface OnDeviceClickListener{
        void onDeviceClick(DeviceModel device);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_device, parent, false);
        return new ViewHolder(view);
    }


    // Affichage des informations de l'appareil dans la vue
    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        DeviceModel device = devices.get(position); // Récupération de l'appareil à partir de la liste

        holder.name.setText(device.getName());
        holder.address.setText(device.getAddress());

        // Gestion du clic sur l'appareil pour ouvrir une nouvelle activité avec le chat
        holder.itemView.setOnClickListener(v -> {
            listener.onDeviceClick(device);
        });
    }

    @Override
    public int getItemCount() {
        return devices.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView name, address;
        public ViewHolder(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tvName);
            address = itemView.findViewById(R.id.tvAddress);
        }
    }
}

