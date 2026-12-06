package in.cropscreen.demo;

import android.app.Activity;
import android.os.Bundle;
import android.net.Uri;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.widget.*;

public class CropScreenActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int padding = (int)(20 * getResources().getDisplayMetrics().density);
        page.setPadding(padding, padding, padding, padding);
        TextView help = new TextView(this);
        help.setText("फोन आणि लॅपटॉप एकाच Wi-Fi वर जोडा.\nConnect to the laptop’s private Wi-Fi and enter the address printed by CropScreen. Scans run on the laptop.");
        page.addView(help);
        EditText address = new EditText(this);
        address.setSingleLine(true);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("http://192.168.1.10:8000");
        address.setText(getPreferences(0).getString("server", ""));
        page.addView(address);
        Button open = new Button(this);
        open.setText("CropScreen उघडा / Open CropScreen");
        page.addView(open);
        setContentView(page);
        open.setOnClickListener(view -> {
            String value = address.getText().toString().trim();
            if (!value.contains("://")) value = "http://" + value;
            try {
                java.net.URI base = new java.net.URI(value);
                if (!"http".equalsIgnoreCase(base.getScheme()) || base.getHost() == null || base.getUserInfo() != null)
                    throw new IllegalArgumentException();
                String[] octets = base.getHost().split("\\.", -1);
                if (octets.length != 4) throw new IllegalArgumentException();
                int[] ip = new int[4];
                for (int i = 0; i < 4; i++) {
                    ip[i] = Integer.parseInt(octets[i]);
                    if (ip[i] < 0 || ip[i] > 255) throw new IllegalArgumentException();
                }
                if (!(ip[0] == 10 || (ip[0] == 192 && ip[1] == 168) || (ip[0] == 172 && ip[1] >= 16 && ip[1] <= 31)))
                    throw new IllegalArgumentException();
                int port = base.getPort() == -1 ? 8000 : base.getPort();
                if (port < 1 || port > 65535) throw new IllegalArgumentException();
                String server = "http://" + base.getHost() + ":" + port + "/";
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(server)));
                getPreferences(0).edit().putString("server", server).apply();
            } catch (ActivityNotFoundException e) {
                address.setError("Open with an installed web browser.");
            } catch (Exception e) {
                address.setError("Use the laptop’s private IPv4 address and port.");
            }
        });
    }
}
