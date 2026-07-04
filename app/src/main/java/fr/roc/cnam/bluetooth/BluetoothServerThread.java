package fr.roc.cnam.bluetooth;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;

import java.io.IOException;
import java.util.UUID;

public class BluetoothServerThread extends Thread {

    // UUID unique pour l'application Bluetooth avec le serveur et le client
    public static final UUID APP_UUID = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

    private final BluetoothServerSocket serverSocket; // Socket serveur Bluetooth
    private final BluetoothAdapter bluetoothAdapter; // Adaptateur Bluetooth
    private volatile boolean isCancelled = false; // Flag pour gérer l'arrêt propre du thread
    private final Context context;


    // Constructeur de la classe BluetoothServerThread
    @SuppressLint("MissingPermission")
    public BluetoothServerThread(Context context, BluetoothAdapter adapter)
            throws IOException {

        this.bluetoothAdapter = adapter;
        this.context = context;

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {

            Toast.makeText(context, "Permissions Bluetooth refusées", Toast.LENGTH_LONG).show();

            serverSocket = null;

        } else {
            // Création d'une instance de socket serveur Bluetooth
            serverSocket = adapter.listenUsingRfcommWithServiceRecord("BT_CHAT", APP_UUID);
        }
    }


    @Override
    public void run() {

        while (!isCancelled) {

            try {

                BluetoothSocket socket = serverSocket.accept(); // Accepte une nouvelle connexion entrante

                if (socket == null)
                    continue;

                Log.i("BT_SERVER", "Connexion de " + socket.getRemoteDevice().getAddress());

                // Appel de la méthode notifyServerSocket du gestionnaire de sockets Bluetooth pour informer l'utilisateur de la connexion entrante
                BluetoothSocketManager.notifyServerSocket(socket);

            }
            catch (IOException e) {

                if (isCancelled)
                    break;

                Log.e("BT_SERVER", "Erreur accept()", e);
            }
        }

        Log.i("BT_SERVER","Serveur arrêté");
    }


    @SuppressLint("MissingPermission")
    public void cancel() {

        isCancelled = true; // Définit le flag isCancelled à true pour indiquer l'arrêt propre du thread

        try {
            if(serverSocket != null){
                serverSocket.close(); // Fermeture du socket serveur
            }
        } catch (IOException e) {
            Log.e("BT_SERVER", "Erreur lors de la fermeture du socket serveur", e);
        }

        BluetoothSocketManager.setServerThread(null); // Réinitialisation du thread de serveur Bluetooth dans le gestionnaire de sockets Bluetooth
    }

}
