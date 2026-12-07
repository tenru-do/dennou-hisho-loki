package com.example.lokiinput;

public final class PasswordDraftTargetTest {
    private static int checks;

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }

    public static void main(String[] args) {
        PasswordDraftTarget draft = new PasswordDraftTarget();
        draft.setPasswordMode(true);
        draft.textChanged(true, "editor-a");
        check(!draft.requiresConfirmation("editor-a"), "same editor needs no confirmation");
        draft.observeTarget("editor-b");
        check(draft.requiresConfirmation("editor-b"), "a different editor is still different after refresh");
        long shown = draft.revision();
        check(draft.permitsApprovedSend(shown, "editor-b", "editor-b"), "unchanged confirmation can send");
        check(!draft.permitsApprovedSend(shown, "editor-b", "editor-c"), "editor changed again during confirmation");
        check(!draft.permitsApprovedSend(shown, "editor-b", null), "no active target while confirming");

        draft.setPasswordMode(false);
        check(draft.requiresConfirmation("editor-b"), "unmasking a nonempty password draft cannot bypass approval");
        check(!draft.permitsApprovedSend(shown, "editor-b", "editor-b"), "mode change invalidates pending approval");
        shown = draft.revision();
        draft.textChanged(true, "editor-b");
        check(!draft.permitsApprovedSend(shown, "editor-b", "editor-b"), "editing invalidates pending approval");
        check(draft.requiresConfirmation("editor-b"), "editing the existing draft does not move its anchor");
        draft.observeTarget(null);
        draft.observeTarget("editor-c");
        check(draft.requiresConfirmation("editor-c"), "disconnect does not move the existing draft's anchor");

        draft.textChanged(false, "editor-c");
        check(!draft.permitsApprovedSend(draft.revision(), "editor-c", "editor-c"), "empty draft cannot be approved");
        draft.textChanged(true, "editor-c");
        check(!draft.requiresConfirmation("editor-d"), "ordinary draft is not subject to the password guard");
        draft.setPasswordMode(true);
        check(draft.requiresConfirmation("editor-d"), "marking an existing draft as password retains its original target");
        draft.textChanged(false, "editor-d");
        draft.textChanged(true, null);
        draft.observeTarget("editor-d");
        check(!draft.requiresConfirmation("editor-d"), "first editor shown anchors the offline draft");
        check(draft.requiresConfirmation("editor-e"), "a later editor still requires approval");
        draft.reset();
        draft.textChanged(true, "editor-d");
        check(!draft.requiresConfirmation("editor-e"), "new sender view starts with no previous draft");
        System.out.println("PASS PasswordDraftTarget: " + checks + " checks");
    }
}
