package fr.roc.cnam.bluetooth;

public class MessageModel {

    // Pour affichage RecyclerView
    private String message; // Le message envoyé ou reçu
    private boolean isMine; // Indique si le message est envoyé par l'utilisateur ou non


    // Pour stockage dans la base de données SQLite
    private int id; // Identifiant du message

    private long timestamp; // Horodatage du message

    public MessageModel(String message, boolean isMine) {
        this.message = message;
        this.isMine = isMine;
        this.timestamp = System.currentTimeMillis(); // Récupération de l'horodatage actuel
    }

    // Constructeur utilisé par SQLite

    public MessageModel(int id, String message, boolean isMine, long timestamp){
        this.id=id;
        this.message=message;
        this.isMine=isMine;
        this.timestamp=timestamp;
    }

    // Getter pour récupérer l'identifiant du message
    public int getId(){
        return id;
    }

    // Getter pour récupérer le message
    public String getMessage() {
        return message;
    }

    // Getter pour savoir si le message est envoyé par l'utilisateur ou non
    public boolean isMine() {
        return isMine;
    }

    // Getter pour récupérer l'horodatage du message
    public long getTimestamp(){
        return timestamp;
    }


    // Setter pour définir l'identifiant du message
    public void setId(int id){
        this.id=id;
    }

    // Setter pour définir l'horodatage du message
    public void setTimestamp(long timestamp){
        this.timestamp=timestamp;
    }
}
