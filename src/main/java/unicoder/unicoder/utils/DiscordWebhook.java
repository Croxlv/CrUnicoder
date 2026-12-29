package unicoder.unicoder.utils;

import java.io.OutputStream;
import java.net.URI;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;

public class DiscordWebhook {
    private final String urlString;

    public DiscordWebhook(String urlString) {
        this.urlString = urlString;
    }

    public void send(String jsonPayload) {
        if (this.urlString != null && !this.urlString.isEmpty() && !this.urlString.equals("BURAYA_DISCORD_WEBHOOK_URL_YAPISTIRIN")) {
            try {
                URL url = URI.create(this.urlString).toURL();
                HttpsURLConnection connection = (HttpsURLConnection)url.openConnection();
                connection.addRequestProperty("Content-Type", "application/json");
                connection.addRequestProperty("User-Agent", "Java-DiscordWebhook");
                connection.setDoOutput(true);
                connection.setRequestMethod("POST");

                try (OutputStream stream = connection.getOutputStream()) {
                    stream.write(jsonPayload.getBytes("UTF-8"));
                    stream.flush();
                }

                connection.getResponseCode();
                connection.disconnect();
            } catch (Exception var9) {
                var9.printStackTrace();
            }
        }
    }
}
