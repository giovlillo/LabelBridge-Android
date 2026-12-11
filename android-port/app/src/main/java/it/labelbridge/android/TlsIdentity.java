package it.labelbridge.android;

import android.content.Context;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.net.ssl.*;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.*;
import org.bouncycastle.cert.jcajce.*;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

final class TlsIdentity {
    private final Context context;
    private final SettingsStore settings;
    TlsIdentity(Context context, SettingsStore settings) { this.context = context; this.settings = settings; }
    File certificate() { return new File(context.getFilesDir(), "labelbridge-ca.cer"); }
    synchronized SSLContext create() throws Exception {
        File file = new File(context.getFilesDir(), "local-tls.p12");
        char[] password = settings.tlsPassword().toCharArray();
        KeyStore store = KeyStore.getInstance("PKCS12");
        if (file.isFile()) { try (InputStream in = new FileInputStream(file)) { store.load(in, password); } }
        else {
            store.load(null, password);
            Provider provider = new BouncyCastleProvider(); SecureRandom random = new SecureRandom();
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048, random);
            KeyPair root = generator.generateKeyPair(), server = generator.generateKeyPair();
            Date from = new Date(System.currentTimeMillis() - 86400000L), until = new Date(System.currentTimeMillis() + 5L * 365 * 86400000L);
            X500Name rootName = new X500Name("CN=LabelBridge Local CA " + java.util.UUID.randomUUID().toString().substring(0, 8));
            JcaX509v3CertificateBuilder rootBuilder = new JcaX509v3CertificateBuilder(rootName, new BigInteger(128, random), from, until, rootName, root.getPublic());
            rootBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.basicConstraints, true, new BasicConstraints(true));
            rootBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.keyUsage, true, new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
            X509Certificate ca = new JcaX509CertificateConverter().setProvider(provider).getCertificate(rootBuilder.build(
                    new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(root.getPrivate())));
            JcaX509v3CertificateBuilder leafBuilder = new JcaX509v3CertificateBuilder(rootName, new BigInteger(128, random), from, until,
                    new X500Name("CN=localhost"), server.getPublic());
            leafBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.basicConstraints, true, new BasicConstraints(false));
            leafBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.keyUsage, true, new KeyUsage(KeyUsage.digitalSignature | KeyUsage.keyEncipherment));
            leafBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.extendedKeyUsage, false, new ExtendedKeyUsage(KeyPurposeId.id_kp_serverAuth));
            leafBuilder.addExtension(org.bouncycastle.asn1.x509.Extension.subjectAlternativeName, false, new GeneralNames(new GeneralName[]{
                    new GeneralName(GeneralName.dNSName, "localhost"), new GeneralName(GeneralName.iPAddress, "127.0.0.1"), new GeneralName(GeneralName.iPAddress, "::1")}));
            X509Certificate leaf = new JcaX509CertificateConverter().setProvider(provider).getCertificate(leafBuilder.build(
                    new JcaContentSignerBuilder("SHA256withRSA").setProvider(provider).build(root.getPrivate())));
            store.setKeyEntry("localhost", server.getPrivate(), password, new java.security.cert.Certificate[]{leaf, ca});
            try (OutputStream out = new FileOutputStream(file)) { store.store(out, password); }
            try (OutputStream out = new FileOutputStream(certificate())) { out.write(ca.getEncoded()); }
        }
        KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()); factory.init(store, password);
        SSLContext ssl = SSLContext.getInstance("TLS"); ssl.init(factory.getKeyManagers(), null, new SecureRandom()); return ssl;
    }
}
