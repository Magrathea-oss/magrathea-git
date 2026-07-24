package works.magrathea.git.governance.application;

import java.util.Objects;

/** Exact result of one validated disposable-ref rebuild. */
public record RebuildDisposableReceipt(
        String repositoryId,
        String disposableRef,
        String oldObjectId,
        String newObjectId,
        String baseRef,
        String replacementTip,
        boolean atomicRefUpdate,
        long bindingRevision,
        String semanticHash,
        boolean conformsToSameCompiledProfile,
        boolean isReplay) {

    public RebuildDisposableReceipt {
        repositoryId = requireText(repositoryId, "repositoryId");
        disposableRef = requireText(disposableRef, "disposableRef");
        oldObjectId = requireText(oldObjectId, "oldObjectId");
        newObjectId = requireText(newObjectId, "newObjectId");
        baseRef = requireText(baseRef, "baseRef");
        replacementTip = requireText(replacementTip, "replacementTip");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        semanticHash = requireText(semanticHash, "semanticHash");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
