package com.example.scanphone;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int FACE = 1, DOS = 2;
    private Bitmap face, dos;
    private boolean googleOuvert;
    private TextView texte;
    private ImageView imageFace, imageDos;
    private Button bouton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ouvrir = this::ouvrirGoogle;

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        if (etat != null) {
            face = etat.getParcelable("face");
            dos = etat.getParcelable("dos");
            googleOuvert = etat.getBoolean("ouvert");
        }
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(48, 48, 48, 48);
        texte = new TextView(this);
        texte.setTextSize(18);
        bouton = new Button(this);
        imageFace = new ImageView(this);
        imageDos = new ImageView(this);
        page.addView(texte);
        page.addView(bouton);
        page.addView(imageFace, new LinearLayout.LayoutParams(-1, 500));
        page.addView(imageDos, new LinearLayout.LayoutParams(-1, 500));
        ScrollView defilement = new ScrollView(this);
        defilement.setFitsSystemWindows(true);
        defilement.addView(page);
        setContentView(defilement);
        afficher();
    }

    private String marque() {
        return Build.MANUFACTURER + " " + Build.MODEL;
    }

    private String cpu() {
        String puce = Build.HARDWARE;
        if (Build.VERSION.SDK_INT >= 31 && !Build.UNKNOWN.equals(Build.SOC_MODEL)) {
            puce = Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL;
        }
        return puce + " (" + Build.SUPPORTED_ABIS[0] + ", "
                + Runtime.getRuntime().availableProcessors() + " coeurs)";
    }

    private void afficher() {
        imageFace.setImageBitmap(face);
        imageDos.setImageBitmap(dos);
        if (face == null) {
            texte.setText("Etape 1 : scannez la FACE du telephone");
            bouton.setText("Scanner la face");
            bouton.setOnClickListener((View v) -> photo(FACE));
        } else if (dos == null) {
            texte.setText("Etape 2 : scannez le DOS du telephone");
            bouton.setText("Scanner le dos");
            bouton.setOnClickListener((View v) -> photo(DOS));
        } else {
            texte.setText("Marque : " + marque() + "\nCPU : " + cpu());
            bouton.setText("Ouvrir Google IA");
            bouton.setOnClickListener((View v) -> ouvrirGoogle());
        }
    }

    private void photo(int code) {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), code);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Aucune application appareil photo", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int code, int resultat, Intent data) {
        super.onActivityResult(code, resultat, data);
        if (resultat != RESULT_OK || data == null || data.getExtras() == null) return;
        Bitmap image = (Bitmap) data.getExtras().get("data");
        if (image == null) return;
        if (code == FACE) face = image;
        if (code == DOS) dos = image;
        afficher();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Apres les deux scans : 5 secondes pour lire, puis Google IA
        if (face != null && dos != null && !googleOuvert) handler.postDelayed(ouvrir, 5000);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ouvrir);
        super.onPause();
    }

    private void ouvrirGoogle() {
        handler.removeCallbacks(ouvrir);
        googleOuvert = true;
        String question = "Telephone " + marque() + ", processeur " + cpu() + " : caracteristiques";
        Uri adresse = Uri.parse("https://www.google.com/search?udm=50&q=" + Uri.encode(question));
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, adresse));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Aucun navigateur", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle etat) {
        super.onSaveInstanceState(etat);
        etat.putParcelable("face", face);
        etat.putParcelable("dos", dos);
        etat.putBoolean("ouvert", googleOuvert);
    }
}
