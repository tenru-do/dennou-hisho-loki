package com.example.lokiinput;

/** Remembers a draft's original editor in memory without keeping any of its contents. */
final class PasswordDraftTarget {
    private String initialTarget;
    private boolean hasText;
    private boolean passwordMode;
    private boolean protectedDraft;
    private long revision;

    void reset() {
        initialTarget = null;
        hasText = false;
        passwordMode = false;
        protectedDraft = false;
        revision++;
    }

    void textChanged(boolean nonempty, String targetToken) {
        revision++;
        hasText = nonempty;
        if (!nonempty) {
            initialTarget = null;
            protectedDraft = false;
            return;
        }
        protectedDraft |= passwordMode;
        observeTarget(targetToken);
    }

    void setPasswordMode(boolean enabled) {
        if (passwordMode == enabled) return;
        passwordMode = enabled;
        if (enabled && hasText) protectedDraft = true;
        revision++;
    }

    void observeTarget(String token) {
        if (hasText && initialTarget == null && token != null) initialTarget = token;
    }

    boolean requiresConfirmation(String token) {
        return protectedDraft && initialTarget != null && token != null && !initialTarget.equals(token);
    }

    boolean permitsApprovedSend(long shownRevision, String shownToken, String currentToken) {
        return hasText && revision == shownRevision && shownToken != null && shownToken.equals(currentToken);
    }

    long revision() {
        return revision;
    }
}
