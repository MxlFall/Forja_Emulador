import java.io.File;
import java.security.*;
import java.security.cert.Certificate;
import java.util.Arrays;
import java.util.HexFormat;

class VerifySigning {
    public static void main(String[] args) {
        char[] store = null, key = null;
        try {
            store = required("KEYSTORE_PASSWORD").toCharArray();
            key = required("KEY_PASSWORD").toCharArray();
            String alias = required("KEY_ALIAS");
            String expected = required("FORJA_CERT_SHA256");
            if (!expected.matches("[0-9a-fA-F]{64}")) throw new IllegalArgumentException();
            KeyStore ks = KeyStore.getInstance(new File(args[0]), store);
            if (!ks.isKeyEntry(alias)) throw new IllegalArgumentException();
            Key entry = ks.getKey(alias,key);
            Certificate cert = ks.getCertificate(alias);
            if (!(entry instanceof PrivateKey) || cert == null) throw new IllegalArgumentException();
            String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
            if (!actual.equalsIgnoreCase(expected)) throw new IllegalArgumentException();
            String algorithm = switch(entry.getAlgorithm()) {
                case "RSA" -> "SHA256withRSA";
                case "EC" -> "SHA256withECDSA";
                default -> throw new IllegalArgumentException();
            };
            byte[] challenge = new byte[32];new SecureRandom().nextBytes(challenge);
            Signature signer = Signature.getInstance(algorithm);
            signer.initSign((PrivateKey)entry);signer.update(challenge);byte[] signature=signer.sign();
            signer.initVerify(cert);signer.update(challenge);
            if(!signer.verify(signature)) throw new IllegalArgumentException();
            System.out.println("Assinatura permanente validada: chave privada, senha, alias, certificado e prova criptográfica conferidos.");
        } catch (Exception ex) {
            System.err.println("Falha na validação da assinatura. Confira os quatro secrets e a variável do certificado no ambiente forja-release.");
            System.exit(1);
        } finally {
            if(store!=null)Arrays.fill(store,'\0');
            if(key!=null)Arrays.fill(key,'\0');
        }
    }
    private static String required(String name) {
        String value=System.getenv(name);
        if(value==null||value.isEmpty())throw new IllegalArgumentException();
        return value;
    }
}
