package fr.roc.cnam.bluetooth;

import static android.bluetooth.BluetoothDevice.*;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    public static final String ROLE_CLIENT="CLIENT"; // Nom de l'extra pour le rôle de client
    public static final String ROLE_SERVER="SERVEUR"; // Nom de l'extra pour le rôle de serveur

    private static final int REQUEST_PERMISSIONS = 100; // Code de demande d'autorisation Bluetooth

    public static final String ROLE_EXTRA="ROLE"; // Nom de l'extra pour le rôle du device (client ou serveur)

    private static final String  TAG = "MainActivity";
    private TextView deviceName, deviceAddress, deviceState, deviceScanMode, tvCount;
    private Button btnScan, btnClose;
    private ProgressBar progressBar;

    private RecyclerView recyclerView1, recyclerView2;
    private DeviceAdapter pairedAdapter; // Adaptateur pour les appareils appairés
    private DeviceAdapter discoveredAdapter; // Adaptateur pour les appareils trouvés

    private final List<DeviceModel> pairedList = new ArrayList<>(); // Liste des appareils appairés

    private final List<DeviceModel> deviceList = new ArrayList<>(); // Liste des appareils trouvés
    private BluetoothAdapter bluetoothAdapter; // Adaptateur Bluetooth
    private BroadcastReceiver receiver; // Récepteur de notifications Bluetooth
    private ActivityResultLauncher<Intent> bluetoothLauncher, discoverableLauncher; // Lanceurs d'activités Bluetooth
    private BluetoothClientThread clientThread; // Thread de client Bluetooth


    @SuppressLint({"HardwareIds", "MissingPermission", "NotifyDataSetChanged", "MissingInflatedId"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BluetoothSocketManager.init(getApplicationContext()); // Initialisation du gestionnaire de sockets Bluetooth

        BluetoothSocketManager.setServerConnectionListener(socket ->

                runOnUiThread(() -> {

                    if (BluetoothSocketManager.isChatOpened()) {

                        // Récupération du listener du thread de connexion Bluetooth si il existe et non null
                        BluetoothConnectedThread.OnMessageReceived listener = BluetoothSocketManager.getConnectedThread() != null ? BluetoothSocketManager.getConnectedThread().getListener() : null;

                        // Remplacement de la connexion existante par la nouvelle connexion avec le listener
                        BluetoothSocketManager.replaceConnection(socket, BluetoothSocketManager.SERVER, listener);

                        return;
                    }

                    // Remplacement de la connexion existante par la nouvelle connexion et sans listener
                    BluetoothSocketManager.replaceConnection(socket, BluetoothSocketManager.SERVER, null);

                    Intent intent = new Intent(MainActivity.this, ChatActivity.class);

                    intent.putExtra(ROLE_EXTRA, ROLE_SERVER);

                    startActivity(intent);
                })
        );

        deviceName = findViewById(R.id.deviceName);
        deviceAddress = findViewById(R.id.deviceAddress);
        deviceState = findViewById(R.id.deviceState);
        deviceScanMode = findViewById(R.id.deviceScanMode);
        tvCount = findViewById(R.id.tvCount);
        btnScan = findViewById(R.id.btnScan);
        btnClose = findViewById(R.id.btnClose);
        progressBar = findViewById(R.id.progressBar);

        btnScan.setEnabled(false); // Désactivation du bouton de recherche Bluetooth


        // Vérification des autorisations nécessaires de recherche et de connexion Bluetooth
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED ||
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_PERMISSIONS);
                return;
            }

        } else {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_PERMISSIONS);
                return;
            }
        }

        // Initialisation de l'adaptateur Bluetooth
        BluetoothManager bluetoothManager = (BluetoothManager)getSystemService(Context.BLUETOOTH_SERVICE);

        if(bluetoothManager == null){
            Toast.makeText(this, "Gestionnaire bluetooth indisponible", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        bluetoothAdapter = bluetoothManager.getAdapter();

        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth non disponible", Toast.LENGTH_LONG).show();
            finish();
            return;
        }



        recyclerView1 = findViewById(R.id.recyclerView1);
        // Initialisation de l'adaptateur avec la liste des appareils appairés
        pairedAdapter = new DeviceAdapter(this, pairedList, device -> {
            // Vérification de l'adresse Bluetooth de l'appareil sélectionné
            if (!BluetoothAdapter.checkBluetoothAddress(device.getAddress())) {
                Toast.makeText(this, "Adresse Bluetooth invalide", Toast.LENGTH_SHORT).show();
                return;
            }else {
                Toast.makeText(this, "Périphérique sélectionné", Toast.LENGTH_SHORT).show();
            }

            // Arrêt de la recherche Bluetooth en cours
            if (bluetoothAdapter.isDiscovering()) {
                bluetoothAdapter.cancelDiscovery();
            }

            // Connexion au device
            connectToDevice(device);
        });
        recyclerView1.setAdapter(pairedAdapter);
        recyclerView1.setLayoutManager(new LinearLayoutManager(this));


        // Récupération de la liste des appareils appairés
        Set<BluetoothDevice> paired = bluetoothAdapter.getBondedDevices();

        for(BluetoothDevice d : paired){
            pairedList.add(new DeviceModel(d.getName(), d.getAddress())
            );
        }
        pairedAdapter.notifyDataSetChanged(); // Mise à jour de l'adaptateur avec la liste des appareils appairés


        recyclerView2 = findViewById(R.id.recyclerView2);
        // Initialisation de l'adaptateur avec la liste des appareils trouvés
        discoveredAdapter = new DeviceAdapter(this, deviceList, device -> {

            // Vérification de l'adresse Bluetooth de l'appareil sélectionné
            if (!BluetoothAdapter.checkBluetoothAddress(device.getAddress())) {
                Toast.makeText(this, "Adresse Bluetooth invalide", Toast.LENGTH_SHORT).show();
                return;
            }else {
                Toast.makeText(this, "Périphérique sélectionné", Toast.LENGTH_SHORT).show();
            }

            // Arrêt de la recherche Bluetooth en cours
            if (bluetoothAdapter.isDiscovering()) {
                bluetoothAdapter.cancelDiscovery();
            }

            // Connexion au device
            connectToDevice(device);
        });
        recyclerView2.setAdapter(discoveredAdapter); // Définition de l'adaptateur dans le RecyclerView
        recyclerView2.setLayoutManager(new LinearLayoutManager(this)); // Définition du gestionnaire de mise en page

        // Lancement de l'activité Bluetooth pour détecter les appareils compatibles
        discoverableLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() != RESULT_CANCELED) {

                        Toast.makeText(this, "Bluetooth détectable", Toast.LENGTH_SHORT).show();

                    } else {
                        Toast.makeText(this, "Bluetooth non détectable", Toast.LENGTH_SHORT).show();
                    }
                });

        // Lancement de l'activité Bluetooth pour activer le Bluetooth
        bluetoothLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {

                    if (result.getResultCode() == RESULT_OK) {

                        btnScan.setEnabled(true); // Activation du bouton de recherche Bluetooth

                        Toast.makeText(this, "Bluetooth activé", Toast.LENGTH_SHORT).show();

                        // 1) D'abord démarrage du serveur RFCOMM
                        startServerThread();

                        // 2) Ensuite rendre le téléphone visible
                        // Si le Bluetooth n'est pas detectable, demande à l'utilisateur de l'activer
                        Intent discoverableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);

                        discoverableBtIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300); // Durée de l'activation en secondes

                        discoverableLauncher.launch(discoverableBtIntent);

                    } else {
                        // Bluetooth non activé
                        Toast.makeText(this, "Bluetooth non activé", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });


        if (bluetoothAdapter != null && !bluetoothAdapter.isEnabled()) {
            // Si l'adaptateur Bluetooth est créé, mais n'est pas activé, demander à l'utilisateur de l'activer
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            bluetoothLauncher.launch(enableBtIntent);
        } else {
            // Si l'adaptateur Bluetooth est déjà activé, demander à l'utilisateur d'activer la détection des appareils compatibles Bluetooth
            // si elle n'est pas déjà activée.

            startServerThread();
            Intent discoverableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverableBtIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300); // Durée de l'activation en secondes
            discoverableLauncher.launch(discoverableBtIntent);
        }



        // Vérification des autorisations nécessaires de connexion Bluetooth
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        String name = " " + bluetoothAdapter.getName();
        String address = " " + bluetoothAdapter.getAddress();
        String state = " " + (bluetoothAdapter.getState() == BluetoothAdapter.STATE_ON ? "ON" : "OFF");
        deviceName.setText(name);
        deviceAddress.setText(address);
        deviceState.setText(state);


        // Vérification du mode de recherche Bluetooth et affichage du résultat
        switch (bluetoothAdapter.getScanMode()) {

            // Cas connectable + détectable → Bluetooth visible par les utilisateurs et détectable par les autres appareils
            case BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE: deviceScanMode.setText("CONNECTABLE + DISCOVERABLE");
                break;

                // Cas connectable + non détectable → Bluetooth non visible par les utilisateurs
            case BluetoothAdapter.SCAN_MODE_CONNECTABLE: deviceScanMode.setText("CONNECTABLE");
                break;

            default:
                // Cas non connectable → Bluetooth non visible par les utilisateurs et non détectable par les autres appareils
                deviceScanMode.setText("NON CONNECTABLE");
        }

        // Gestion du clic sur le bouton de recherche Bluetooth
        btnScan.setOnClickListener(v -> startDiscovery());

        // Gestion du clic sur le bouton de fermeture de l'activité
        btnClose.setOnClickListener(v -> finish());

        Log.i(TAG, "isEnabled = " + bluetoothAdapter.isEnabled());
        Log.i(TAG, "state = " + bluetoothAdapter.getState());
    }

    // Mise à jour des informations du Bluetooth
    @SuppressLint("MissingPermission")
    private void updateBluetoothInfos() {

        if(bluetoothAdapter == null) return;

        // Récupération de l'état du Bluetooth
        String state = bluetoothAdapter.getState() == BluetoothAdapter.STATE_ON ? "ON" : "OFF";

        deviceState.setText(state);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {

            return;
        }
        switch (bluetoothAdapter.getScanMode()) {

            // Cas connectable + détectable → Bluetooth visible par les utilisateurs et détectable par les autres appareils
            case BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE:
                deviceScanMode.setText("CONNECTABLE + DISCOVERABLE");
                break;
            // Cas connectable + non détectable → Bluetooth non visible par les utilisateurs
            case BluetoothAdapter.SCAN_MODE_CONNECTABLE:
                deviceScanMode.setText("CONNECTABLE");
                break;

            // Cas non connectable → Bluetooth non visible par les utilisateurs et non détectable par les autres appareils
            default:
                deviceScanMode.setText("NON CONNECTABLE");
                break;
        }
    }


    //Creation de la methode de démarrage du serveur
    @SuppressLint("MissingPermission")
    private void startServerThread() {

        BluetoothServerThread server = BluetoothSocketManager.getServerThread(); // Récupération du thread de serveur Bluetooth

        if(server != null && server.isAlive()){
            return;
        }

        try {

            server = new BluetoothServerThread(this, bluetoothAdapter);

            BluetoothSocketManager.setServerThread(server); // Stockage du thread de serveur Bluetooth dans le gestionnaire de sockets Bluetooth

            server.start();

            Log.i("BT_SERVER","Serveur lancé et en attente...");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @SuppressLint({"MissingPermission", "NotifyDataSetChanged"})
    private void startDiscovery() {

        Log.i(TAG, "startDiscovery: " + bluetoothAdapter.isDiscovering());
        progressBar.setVisibility(View.VISIBLE);

        deviceList.clear(); // Effacement de la liste des appareils trouvés
        discoveredAdapter.notifyDataSetChanged(); // Mise à jour de l'adaptateur de la liste des appareils trouvés pour afficher la liste vide


        // Vérification des autorisations nécessaires de recherche Bluetooth
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                return;
            }

        } else {

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return;
            }

        }

        if(receiver != null){
            try{
                unregisterReceiver(receiver);
            }catch(Exception ignored){}
        }

        receiver = new BroadcastReceiver() {

            public void onReceive(Context context, Intent intent) {

                    // Récupération de l'action de l'intent
                    String action = intent.getAction();


                    // Si l'action est ACTION_DISCOVERY_STARTED, on informe l'utilisateur du début de la recherche
                    if (BluetoothAdapter.ACTION_DISCOVERY_STARTED.equals(action)) {
                        btnScan.setEnabled(false);
                        Toast.makeText(MainActivity.this, "Recherche Bluetooth en cours...", Toast.LENGTH_SHORT).show();
                    }

                    // Si l'action est ACTION_DISCOVERY_FINISHED, on informe l'utilisateur de la fin de la recherche
                    if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)) {
                        btnScan.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(MainActivity.this, "Recherche Bluetooth terminée", Toast.LENGTH_SHORT).show();
                    }


                    // Si l'action est ACTION_FOUND, on ajoute l'appareil trouvé à la liste
                    if (BluetoothDevice.ACTION_FOUND.equals(action)) {


                        //Recuperation de la liste des appareils trouvés et ajout dans la liste
                        BluetoothDevice device = null;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            device = intent.getParcelableExtra(EXTRA_DEVICE, BluetoothDevice.class);
                        }

                        // Vérification des autorisations nécessaires de connexion Bluetooth
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

                            if (ActivityCompat.checkSelfPermission(MainActivity.this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                                return;
                            }

                        } else {

                            if (ActivityCompat.checkSelfPermission(MainActivity.this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                                return;
                            }

                        }

                        // Ajout de l'appareil trouvé à la liste
                        if (device!=null) {

                            Log.i(TAG, "Device trouvé : " + device.getName() + " / " + device.getAddress());

                            String nameDevice = device.getName();
                            String addressDevice = device.getAddress();

                            // Si le nom de l'appareil est null (caché), on le remplace par "Unknown device"
                            if(nameDevice == null){
                                nameDevice = "Unknown device";
                            }

                            boolean exists = false; // Flag pour savoir si l'appareil est déjà dans la liste

                            //Vérification si l'appareil est déjà dans la liste des appareils trouvés et si oui, on ne l'ajoute pas à la liste
                            for(DeviceModel d : deviceList){
                                if(d.getAddress().equals(addressDevice)){
                                    exists = true;
                                    break;
                                }
                            }

                            // Si l'appareil n'est pas déjà dans la liste, on l'ajoute
                            if(!exists){
                                deviceList.add(new DeviceModel(nameDevice, addressDevice));
                                discoveredAdapter.notifyDataSetChanged();
                            }

                            // Mise à jour du texte du TextView tvCount pour afficher le nombre d'appareils trouvés
                            String nbr = " -> Nombre d'appareils trouvés : " + deviceList.size();
                            tvCount.setText(nbr);
                            tvCount.setVisibility(View.VISIBLE);
                        }

                    }
                }

        };

        IntentFilter filter = new IntentFilter();

        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        filter.addAction(BluetoothDevice.ACTION_FOUND);


        registerReceiver(receiver, filter);



        // Vérification de l'état du Bluetooth
        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Bluetooth désactivé", Toast.LENGTH_SHORT).show();
            return;
        }

        // Arrêt de la recherche Bluetooth en cours
        if (bluetoothAdapter.isDiscovering()) {
            bluetoothAdapter.cancelDiscovery();
        }

        // Lancement de la recherche Bluetooth
        boolean started = bluetoothAdapter.startDiscovery();

        if(!started){
            progressBar.setVisibility(View.GONE);

            Toast.makeText(this, "Impossible de démarrer la découverte Bluetooth", Toast.LENGTH_LONG).show();
        }

    }

    // Connexion au device Bluetooth en tant que client et lancement de l'activité ChatActivity
    @SuppressLint("MissingPermission")
    private void connectToDevice(DeviceModel device) {

        if(BluetoothSocketManager.isChatOpened()){
            Toast.makeText(this, "Chat déjà ouvert", Toast.LENGTH_SHORT).show();
            return;
        }

        BluetoothDevice bluetoothDevice = bluetoothAdapter.getRemoteDevice(device.getAddress()); // Récupération de l'appareil Bluetooth

        clientThread = new BluetoothClientThread (bluetoothDevice, new BluetoothClientThread.ConnectionListener() {

                // Si la connexion est réussie, on informe l'utilisateur
                @Override
                public void onConnected(BluetoothSocket socket) {

                    runOnUiThread(() -> {

                        BluetoothSocketManager.replaceConnection(socket, BluetoothSocketManager.CLIENT, null);


                        Toast.makeText(MainActivity.this, "Connexion réussie", Toast.LENGTH_SHORT).show();

                        Intent intent = new Intent(MainActivity.this, ChatActivity.class);

                        intent.putExtra(ROLE_EXTRA, ROLE_CLIENT);

                        startActivity(intent);
                    });
                }

                // Si la connexion échoue, on informe l'utilisateur
                @Override
                public void onFailed() {

                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "Connexion impossible", Toast.LENGTH_LONG).show();
                    });
                }
            });

        BluetoothSocketManager.setClientThread(clientThread); // Stockage du thread de client Bluetooth dans le gestionnaire de sockets

        clientThread.start();
    }

    // Gestion des autorisations de Bluetooth
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_PERMISSIONS) {

            boolean granted = true;

            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    granted = false;
                    break;
                }
            }

            if (granted) {
                recreate();
            } else {
                Toast.makeText(this, "Permissions Bluetooth refusées", Toast.LENGTH_LONG).show();
            }
        }
    }

    // Démarrage du thread de serveur Bluetooth
    @Override
    protected void onResume(){

        super.onResume();

        updateBluetoothInfos(); // Mise à jour des informations du Bluetooth

        BluetoothSocket socket = BluetoothSocketManager.getSocket(); // Récupération du socket Bluetooth

        BluetoothConnectedThread thread = BluetoothSocketManager.getConnectedThread(); // Récupération du thread de connexion Bluetooth

        BluetoothSocketManager.setChatOpened(socket != null && thread != null && thread.isRunning());
    }

    // Arrêt du thread de serveur Bluetooth et du receiver
    @Override
    protected void onDestroy(){

        super.onDestroy();

        if(receiver != null){

            try{

                unregisterReceiver(receiver); // Déconnexion du receiver

            }catch(Exception ignored){}
        }


        if(isFinishing()){

            BluetoothSocketManager.clearBluetooth(); // Réinitialisation du gestionnaire de sockets Bluetooth

        }



    }
}
