package com.zeus.launcher;

import android.content.Context;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

import javax.crypto.Cipher;

/**
 * Petit client ADB, pour que Zeus puisse faire le boost lui-meme, sans PC.
 *
 * La tele se connecte a son propre "debogage reseau" (127.0.0.1:5555), exactement comme le ferait
 * Zeus Boost depuis un PC. La premiere fois, Android affiche "Autoriser le debogage ?" : rien ne se
 * passe sans l'accord de la personne devant la tele. La cle reste dans les donnees privees de Zeus.
 */
final class AdbZeus implements java.io.Closeable {

    static final class Refus extends IOException {
        Refus(String m) {
            super(m);
        }
    }

    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f,
            CLSE = 0x45534c43, WRTE = 0x45545257, STLS = 0x534c5453;
    private static final int VERSION = 0x01000000, MAXDATA = 4096;
    private static final int AUTH_JETON = 1, AUTH_SIGNATURE = 2, AUTH_CLE_PUBLIQUE = 3;

    /** Prefixe DigestInfo SHA-1 : adb signe le jeton comme une empreinte SHA-1. */
    private static final byte[] SHA1_INFO = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a,
            0x05, 0x00, 0x04, 0x14};

    private final Socket s;
    private final DataInputStream in;
    private final OutputStream out;
    private int maxData = MAXDATA;
    private int prochainId = 1;

    private AdbZeus(Socket s) throws IOException {
        this.s = s;
        in = new DataInputStream(s.getInputStream());
        out = s.getOutputStream();
    }

    /**
     * Se connecte et s'authentifie. Si la tele ne connait pas encore la cle de Zeus, elle affiche
     * la fenetre d'autorisation : on attend jusqu'a attenteAccordMs que la personne accepte.
     */
    static AdbZeus connecter(Context c, String hote, int port, long attenteAccordMs) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(hote, port), 3000);
        s.setSoTimeout(10000);
        AdbZeus a = new AdbZeus(s);
        try {
            a.ecrire(CNXN, VERSION, MAXDATA, "host::zeus\0".getBytes(StandardCharsets.UTF_8));
            KeyPair cles = cles(c);
            boolean signe = false, clePubliqueEnvoyee = false;
            while (true) {
                Message m = a.lire();
                if (m.cmd == CNXN) {
                    a.maxData = Math.max(1024, Math.min(m.arg1, 256 * 1024));
                    s.setSoTimeout(15000);
                    return a;
                }
                if (m.cmd == STLS) {
                    throw new Refus("tls");
                }
                if (m.cmd != AUTH || m.arg0 != AUTH_JETON) continue;
                if (!signe) {
                    a.ecrire(AUTH, AUTH_SIGNATURE, 0, signer((RSAPrivateKey) cles.getPrivate(), m.data));
                    signe = true;
                } else if (!clePubliqueEnvoyee) {
                    // Cle inconnue : la tele va demander "Autoriser le debogage ?"
                    a.ecrire(AUTH, AUTH_CLE_PUBLIQUE, 0, clePubliqueAdb((RSAPublicKey) cles.getPublic()));
                    clePubliqueEnvoyee = true;
                    s.setSoTimeout((int) attenteAccordMs);
                } else {
                    throw new Refus("refuse");
                }
            }
        } catch (IOException e) {
            a.close();
            if (e instanceof java.net.SocketTimeoutException) throw new Refus("pas_de_reponse");
            throw e;
        } catch (Exception e) {
            a.close();
            throw new IOException(e);
        }
    }

    /** Lance une commande shell et renvoie sa sortie (texte). */
    String sh(String commande) throws IOException {
        int local = prochainId++;
        ecrire(OPEN, local, 0, ("shell:" + commande + "\0").getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        int distant = 0;
        while (true) {
            Message m = lire();
            if (m.arg1 != local && m.cmd != CNXN) continue;  // message d'un autre flux : ignore
            if (m.cmd == OKAY) {
                distant = m.arg0;
            } else if (m.cmd == WRTE) {
                distant = m.arg0;
                sortie.write(m.data);
                ecrire(OKAY, local, distant, null);
            } else if (m.cmd == CLSE) {
                if (distant != 0) ecrire(CLSE, local, distant, null);
                break;
            }
        }
        return new String(sortie.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    @Override
    public void close() {
        try {
            s.close();
        } catch (IOException ignore) {
        }
    }

    // ------------------------------------------------------------------ protocole

    private static final class Message {
        int cmd, arg0, arg1;
        byte[] data;
    }

    private void ecrire(int cmd, int arg0, int arg1, byte[] data) throws IOException {
        int n = data == null ? 0 : data.length;
        int somme = 0;
        if (data != null) for (byte b : data) somme += b & 0xff;
        ByteBuffer t = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        t.putInt(cmd).putInt(arg0).putInt(arg1).putInt(n).putInt(somme).putInt(~cmd);
        synchronized (out) {
            out.write(t.array());
            if (n > 0) out.write(data);
            out.flush();
        }
    }

    private Message lire() throws IOException {
        byte[] t = new byte[24];
        in.readFully(t);
        ByteBuffer b = ByteBuffer.wrap(t).order(ByteOrder.LITTLE_ENDIAN);
        Message m = new Message();
        m.cmd = b.getInt();
        m.arg0 = b.getInt();
        m.arg1 = b.getInt();
        int n = b.getInt();
        b.getInt();
        int magie = b.getInt();
        if (magie != ~m.cmd || n < 0 || n > 1024 * 1024) throw new IOException("protocole");
        m.data = new byte[n];
        in.readFully(m.data);
        return m;
    }

    // ------------------------------------------------------------------ cles

    private static KeyPair cles(Context c) throws Exception {
        File dossier = new File(c.getFilesDir(), "adb");
        File fPriv = new File(dossier, "cle"), fPub = new File(dossier, "cle.pub");
        KeyFactory kf = KeyFactory.getInstance("RSA");
        if (fPriv.exists() && fPub.exists()) {
            try {
                return new KeyPair(kf.generatePublic(new X509EncodedKeySpec(lireFichier(fPub))),
                        kf.generatePrivate(new PKCS8EncodedKeySpec(lireFichier(fPriv))));
            } catch (Exception ignore) {
                // cle abimee : on en refait une
            }
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair kp = g.generateKeyPair();
        dossier.mkdirs();
        ecrireFichier(fPriv, kp.getPrivate().getEncoded());
        ecrireFichier(fPub, kp.getPublic().getEncoded());
        return kp;
    }

    private static byte[] lireFichier(File f) throws IOException {
        try (InputStream i = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] tampon = new byte[4096];
            int n;
            while ((n = i.read(tampon)) > 0) o.write(tampon, 0, n);
            return o.toByteArray();
        }
    }

    private static void ecrireFichier(File f, byte[] d) throws IOException {
        try (OutputStream o = new FileOutputStream(f)) {
            o.write(d);
        }
    }

    /** Signature PKCS#1 v1.5 du jeton, comme adb (RSA_sign avec NID_sha1). */
    static byte[] signer(RSAPrivateKey cle, byte[] jeton) throws Exception {
        int k = (cle.getModulus().bitLength() + 7) / 8;
        byte[] em = new byte[k];
        int t = SHA1_INFO.length + jeton.length;
        em[0] = 0;
        em[1] = 1;
        for (int i = 2; i < k - t - 1; i++) em[i] = (byte) 0xff;
        em[k - t - 1] = 0;
        System.arraycopy(SHA1_INFO, 0, em, k - t, SHA1_INFO.length);
        System.arraycopy(jeton, 0, em, k - jeton.length, jeton.length);
        Cipher ch = Cipher.getInstance("RSA/ECB/NoPadding");
        ch.init(Cipher.ENCRYPT_MODE, cle);
        return ch.doFinal(em);
    }

    /** Cle publique au format attendu par adbd (struct RSAPublicKey en base64, puis un nom). */
    static byte[] clePubliqueAdb(RSAPublicKey cle) {
        int mots = 2048 / 32;
        BigInteger n = cle.getModulus();
        BigInteger r32 = BigInteger.ONE.shiftLeft(32);
        BigInteger n0inv = n.mod(r32).modInverse(r32).negate().mod(r32);
        BigInteger rr = BigInteger.ONE.shiftLeft(4096).mod(n);
        ByteBuffer b = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(mots);
        b.putInt(n0inv.intValue());
        b.put(petitBoutiste(n, 256));
        b.put(petitBoutiste(rr, 256));
        b.putInt(cle.getPublicExponent().intValue());
        String texte = Base64.encodeToString(b.array(), Base64.NO_WRAP) + " zeus@" + android.os.Build.MODEL + "\0";
        return texte.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] petitBoutiste(BigInteger v, int taille) {
        byte[] gros = v.toByteArray();   // grand-boutiste, peut avoir un 0 en tete
        byte[] r = new byte[taille];
        for (int i = 0; i < taille && i < gros.length; i++) r[i] = gros[gros.length - 1 - i];
        return r;
    }
}
