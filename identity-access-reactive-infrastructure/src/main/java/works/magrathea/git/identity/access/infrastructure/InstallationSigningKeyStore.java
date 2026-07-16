package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;

/** Atomic owner-only installation storage for one P-256 signing key version. */
public final class InstallationSigningKeyStore {

    public static final String SIGNING_MATERIAL_FILENAME = "local-access-signing-material.bin";

    private static final int FORMAT_VERSION = 1;
    private static final int MAX_KEY_BYTES = 4096;
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path materialPath;
    private final SigningMaterial material;

    public InstallationSigningKeyStore(Path dataDirectory) {
        Path directory = OwnerOnlyInstallationLock.validateDirectory(dataDirectory);
        materialPath = directory.resolve(SIGNING_MATERIAL_FILENAME);
        material = loadOrCreate(directory);
    }

    public SigningMaterial material() {
        return material;
    }

    public Path materialPath() {
        return materialPath;
    }

    private SigningMaterial loadOrCreate(Path directory) {
        if (Files.exists(materialPath, NOFOLLOW_LINKS)) {
            return load();
        }
        SigningMaterial generated = generate();
        Path temporary = directory.resolve("." + SIGNING_MATERIAL_FILENAME + "." + randomKid() + ".tmp");
        byte[] encoded = encode(generated);
        try {
            try (FileChannel channel = FileChannel.open(
                    temporary,
                    Set.of(CREATE_NEW, WRITE),
                    PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS))) {
                ByteBuffer bytes = ByteBuffer.wrap(encoded);
                while (bytes.hasRemaining()) {
                    channel.write(bytes);
                }
                channel.force(true);
            }
            Files.createLink(materialPath, temporary);
            Files.delete(temporary);
            forceDirectory(directory);
            validateMaterialFile();
            return generated;
        } catch (FileAlreadyExistsException race) {
            deleteQuietly(temporary, race);
            return load();
        } catch (IOException | UnsupportedOperationException failure) {
            deleteQuietly(temporary, failure);
            throw new LocalAdministratorInfrastructureException(failure);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    private SigningMaterial load() {
        validateMaterialFile();
        byte[] encoded;
        try {
            encoded = Files.readAllBytes(materialPath);
        } catch (IOException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(encoded))) {
            if (input.readInt() != FORMAT_VERSION) {
                throw new LocalAdministratorInfrastructureException();
            }
            String kid = input.readUTF();
            byte[] privateBytes = readBounded(input);
            byte[] publicBytes = readBounded(input);
            if (input.read() != -1) {
                throw new LocalAdministratorInfrastructureException();
            }
            try {
                KeyFactory factory = KeyFactory.getInstance("EC");
                ECPrivateKey privateKey = (ECPrivateKey) factory.generatePrivate(
                        new PKCS8EncodedKeySpec(privateBytes));
                ECPublicKey publicKey = (ECPublicKey) factory.generatePublic(
                        new X509EncodedKeySpec(publicBytes));
                requireOpaqueKid(kid);
                return new SigningMaterial(kid, privateKey, publicKey);
            } finally {
                Arrays.fill(privateBytes, (byte) 0);
                Arrays.fill(publicBytes, (byte) 0);
            }
        } catch (IOException | java.security.GeneralSecurityException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    private static SigningMaterial generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"), new SecureRandom());
            KeyPair pair = generator.generateKeyPair();
            ECPublicKey publicKey = (ECPublicKey) pair.getPublic();
            return new SigningMaterial(
                    randomKid(), (ECPrivateKey) pair.getPrivate(), publicKey);
        } catch (java.security.GeneralSecurityException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static byte[] encode(SigningMaterial material) {
        byte[] privateBytes = material.privateKey().getEncoded();
        byte[] publicBytes = material.publicKey().getEncoded();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(FORMAT_VERSION);
            output.writeUTF(material.kid());
            output.writeInt(privateBytes.length);
            output.write(privateBytes);
            output.writeInt(publicBytes.length);
            output.write(publicBytes);
            output.flush();
            return bytes.toByteArray();
        } catch (IOException impossibleMemoryFailure) {
            throw new LocalAdministratorInfrastructureException(impossibleMemoryFailure);
        } finally {
            Arrays.fill(privateBytes, (byte) 0);
            Arrays.fill(publicBytes, (byte) 0);
        }
    }

    private void validateMaterialFile() {
        try {
            PosixFileAttributes attributes = Files.readAttributes(
                    materialPath, PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static byte[] readBounded(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length <= 0 || length > MAX_KEY_BYTES) {
            throw new LocalAdministratorInfrastructureException();
        }
        return input.readNBytes(length);
    }

    private static void requireP256(
            ECPrivateKey privateKey, ECPublicKey publicKey) {
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            ECParameterSpec expected = parameters.getParameterSpec(ECParameterSpec.class);
            if (!sameParameters(expected, privateKey.getParams())
                    || !sameParameters(expected, publicKey.getParams())) {
                throw new LocalAdministratorInfrastructureException();
            }

            byte[] proof = "magrathea-git-key-correspondence"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initSign(privateKey);
            signer.update(proof);
            byte[] signature = signer.sign();
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(publicKey);
            verifier.update(proof);
            if (!verifier.verify(signature)) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (java.security.GeneralSecurityException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static boolean sameParameters(
            ECParameterSpec expected, ECParameterSpec actual) {
        return actual != null
                && expected.getCurve().equals(actual.getCurve())
                && expected.getGenerator().equals(actual.getGenerator())
                && expected.getOrder().equals(actual.getOrder())
                && expected.getCofactor() == actual.getCofactor();
    }

    private static void requireOpaqueKid(String kid) {
        try {
            if (kid.contains("=")
                    || Base64.getUrlDecoder().decode(kid).length < 16) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (IllegalArgumentException invalidKid) {
            throw new LocalAdministratorInfrastructureException(invalidKid);
        }
    }

    private static String randomKid() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    private static void forceDirectory(Path directory) throws IOException {
        try (FileChannel channel = FileChannel.open(directory, READ)) {
            channel.force(true);
        }
    }

    private static void deleteQuietly(Path path, Exception originalFailure) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException deletionFailure) {
            originalFailure.addSuppressed(deletionFailure);
        }
    }

    public record SigningMaterial(
            String kid, ECPrivateKey privateKey, ECPublicKey publicKey) {
        public SigningMaterial {
            requireOpaqueKid(kid);
            if (privateKey == null || publicKey == null) {
                throw new IllegalArgumentException("Signing keys are required");
            }
            requireP256(privateKey, publicKey);
        }
    }
}
