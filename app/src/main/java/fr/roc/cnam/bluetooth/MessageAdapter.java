package fr.roc.cnam.bluetooth;


import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;


import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;


import java.util.List;


public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.ViewHolder>{
    private List<MessageModel> messages; // Liste des messages à afficher


    public MessageAdapter(List<MessageModel> messages){

        this.messages = messages;

    }


    @Override
    public int getItemViewType(int position){

        // Détermine si le message est envoyé par l'utilisateur ou non
        if(messages.get(position).isMine())
            return 1;
        else
            return 0;
    }


    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType){

        int layout; // Identifiant du layout à utiliser pour afficher le message

        if(viewType == 1){

            layout = R.layout.item_message_sent; // Utilisation du layout item_message_sent pour afficher le message envoyé

        }else{

            layout = R.layout.item_message_received; // Utilisation du layout item_message_received pour afficher le message reçu

        }

        View view = LayoutInflater.from(parent.getContext()).inflate(layout,parent,false);

        return new ViewHolder(view);

    }



    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position){

        // Affichage du message dans le TextView tvMessage du ViewHolder correspondant au message à afficher
        holder.tvMessage.setText(messages.get(position).getMessage());
    }



    @Override
    public int getItemCount(){

        return messages.size();

    }

    static class ViewHolder extends RecyclerView.ViewHolder{
        TextView tvMessage;

        public ViewHolder(@NonNull View itemView){

            super(itemView);

            tvMessage = itemView.findViewById(R.id.tvMessage);
        }
    }
}