package works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.Objects;

import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

public final class CompiledPolicyValidators {
    private CompiledPolicyValidators() {
    }

    public static void validateLifecycleStartDeclarations(List<LifecycleStartDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            LifecycleStartDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                LifecycleStartDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("lifecycle start operations must be unique");
                }
                if (left.destinationPrefix().startsWith(right.destinationPrefix())
                        || right.destinationPrefix().startsWith(left.destinationPrefix())) {
                    throw new IllegalArgumentException("lifecycle start destination prefixes must not overlap");
                }
            }
        }
    }

    public static void validateLifecycleAbandonDeclarations(List<LifecycleAbandonDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            LifecycleAbandonDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                LifecycleAbandonDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("lifecycle abandonment operations must be unique");
                }
                if (left.lifecycleClass().name().equals(right.lifecycleClass().name())) {
                    throw new IllegalArgumentException("lifecycle abandonment classes must be unique");
                }
                if (left.lifecycleClass().refPrefix().startsWith(right.lifecycleClass().refPrefix())
                        || right.lifecycleClass().refPrefix().startsWith(left.lifecycleClass().refPrefix())) {
                    throw new IllegalArgumentException("lifecycle abandonment source prefixes must not overlap");
                }
            }
        }
    }

    public static void validateSupportFinishDeclarations(List<SupportFinishDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            SupportFinishDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                SupportFinishDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("support finish operations must be unique");
                }
                if (left.sourceClass().name().equals(right.sourceClass().name())) {
                    throw new IllegalArgumentException("support finish source classes must be unique");
                }
                if (left.sourceClass().refPrefix().startsWith(right.sourceClass().refPrefix())
                        || right.sourceClass().refPrefix().startsWith(left.sourceClass().refPrefix())) {
                    throw new IllegalArgumentException("support finish source prefixes must not overlap");
                }
            }
        }
    }

    public static void validateDisposableRefDeclarations(List<DisposableRefDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            DisposableRefDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                DisposableRefDeclaration right = declarations.get(rightIndex);
                if (left.exactDisposablePrefix().startsWith(right.exactDisposablePrefix())
                        || right.exactDisposablePrefix().startsWith(left.exactDisposablePrefix())) {
                    throw new IllegalArgumentException("disposable ref prefixes must not overlap");
                }
            }
        }
    }

    public static String requireRefMappingPrefix(
            String value, String name, String namespace, boolean trailingSlashRequired) {
        requireText(value, name);
        if (!value.startsWith(namespace)
                || (trailingSlashRequired && !value.endsWith("/"))
                || value.contains("//")
                || value.contains("..")
                || value.contains("@{")
                || value.indexOf('\\') >= 0
                || value.chars().anyMatch(character -> Character.isWhitespace(character)
                        || Character.isISOControl(character))) {
            throw new IllegalArgumentException(name + " must be a valid exact ref mapping prefix");
        }
        requireExactRef(value + "instance", name + ".candidateRef");
        return value;
    }

    public static String requireExactRef(String value, String name) {
        requireText(value, name);
        boolean invalidComponent = false;
        for (String component : value.split("/", -1)) {
            if (!isValidRefComponent(component)) {
                invalidComponent = true;
                break;
            }
        }
        if (!value.startsWith("refs/")
                || value.endsWith("/")
                || value.contains("//")
                || value.contains("..")
                || value.contains("@{")
                || invalidComponent) {
            throw new IllegalArgumentException(name + " must be a valid exact ref");
        }
        return value;
    }

    public static String requireSingleRefSegment(String value, String name) {
        if (!isCanonicalSingleRefSegment(value)) {
            throw new IllegalArgumentException(name + " must be one bounded ref segment");
        }
        return value;
    }

    public static boolean isCanonicalSingleRefSegment(String value) {
        return value != null && value.length() <= 128 && isValidRefComponent(value);
    }

    public static boolean isValidRefComponent(String value) {
        return value != null
                && !value.isEmpty()
                && !value.startsWith(".")
                && !value.endsWith(".")
                && !value.endsWith(".lock")
                && !value.contains("..")
                && !value.contains("@{")
                && value.indexOf('/') < 0
                && value.chars().noneMatch(character -> Character.isWhitespace(character)
                        || Character.isISOControl(character)
                        || character == 0x7f
                        || "~^:?*[\\".indexOf(character) >= 0);
    }

    public static void requireProfileSelection(ProfileSelection selection, String name) {
        Objects.requireNonNull(selection, name);
        requireText(selection.family(), name + ".family");
        requireText(selection.version(), name + ".version");
        requireText(selection.semanticHash(), name + ".semanticHash");
    }

    public static void requirePositiveRevision(long revision, String name) {
        if (revision < 1) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    public static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
