package fr.roc.cnam.bluetooth;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.IOException;

public class BluetoothClientThread extends Thread {

    private final BluetoothDevice device; // Device Bluetooth
    private volatile BluetoothSocket socket; // Socket Bluetooth

    private ConnectionListener listener; // Interface pour gérer les connexions entrantes avec les clients et les erreurs de connexion

    // Constructeur de la classe BluetoothClientThread qui initialise le device Bluetooth
    public BluetoothClientThread(BluetoothDevice device, ConnectionListener listener){

        this.device=device;
        this.listener=listener;
    }


    // Interface pour gérer les connexions entrantes avec les clients et les erreurs de connexion
    public interface ConnectionListener{
        void onConnected(BluetoothSocket socket);
        void onFailed();
    }

    @SuppressLint("MissingPermission")
    @Override
    public void run() {

        try {

            Log.i("BT_CLIENT", "Création socket");
            // Création d'une instance de socket Bluetooth avec le device et le UUID unique pour établir une connexion avec le device
            socket = device.createRfcommSocketToServiceRecord(BluetoothServerThread.APP_UUID);


            Log.i("BT_CLIENT", "Connexion au device");

            // Annuler la découverte, car elle ralentit la connexion et peut la faire échouer
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            try {
                if (adapter != null && adapter.isDiscovering()) {
                    adapter.cancelDiscovery();
                }
            } catch (SecurityException e) {
                Log.w("BT_CLIENT", "Impossible d'annuler la découverte (permission manquante)", e);
            }

            if(isInterrupted()){
                return;
            }

            // Connexion au device Bluetooth avec le socket Bluetooth créé
            socket.connect();

            if(isInterrupted()){

                socket.close();
                return;
            }

            if(listener != null){
                listener.onConnected(socket); // Appel de la méthode onConnected de l'interface ConnectionListener avec le socket Bluetooth créé
            }

            Log.i("BT_CLIENT", "Connexion réussie");


        } catch (IOException e) {

            // Fermeture du socket Bluetooth en cas d'erreur de connexion
            try {
                if (socket != null) {
                    socket.close();
                }
            } catch (IOException ignored) {}

            Log.e("BT_CLIENT", "Erreur connexion", e);

            socket = null; // Réinitialisation du socket Bluetooth en cas d'erreur de connexion

            if(listener != null){
                listener.onFailed(); // Appel de la méthode onFailed de l'interface ConnectionListener en cas d'erreur de connexion
            }
        }finally{
            interrupt(); // Arrêt du thread
        }
    }


    // Fermeture du socket Bluetooth
    public void cancel() {

        interrupt(); // Arrêt du thread

        try {

            if(socket != null){
                socket.close(); // Fermeture du socket Bluetooth
            }

        } catch(IOException ignored){}

    }


}
