package com.example.stafflink;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class ChatMessageRenderer {

    private ChatMessageRenderer() { }

    public static View create(LinearLayout parent, String senderName,
                              String messageText, Date sentAt, boolean mine) {
        View view = LayoutInflater.from(parent.getContext()).inflate(
                mine ? R.layout.item_chat_message_mine : R.layout.item_chat_message,
                parent, false);

        TextView nameView = view.findViewById(R.id.chatMessageSender);
        TextView textView = view.findViewById(R.id.chatMessageBody);
        TextView timeView = view.findViewById(R.id.chatMessageTime);
        TextView initialsView = view.findViewById(R.id.chatMessageInitials);

        nameView.setText(senderName);
        textView.setText(messageText);
        if (initialsView != null) {
            initialsView.setText(initials(senderName));
        }

        timeView.setText(sentAt == null
                ? "Sending..."
                : new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                .format(sentAt));
        return view;
    }

    static String initials(String name) {
        if (name == null) {
            return "?";
        }
        String[] parts = name.trim().split("\\s+");
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.length && result.length() < 2; i++) {
            if (!parts[i].isEmpty()) {
                result.append(Character.toUpperCase(parts[i].charAt(0)));
            }
        }
        return result.length() == 0 ? "?" : result.toString();
    }
}