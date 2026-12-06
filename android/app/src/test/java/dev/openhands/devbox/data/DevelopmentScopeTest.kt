package dev.openhands.devbox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DevelopmentScopeTest {
    @Test
    fun onlyConfiguredOwnerAndRepoBecomeDevelopmentTargets() {
        assertEquals("niknight1403/Agentforge2", DevelopmentScope.developmentRepository("Niknight1403/agentforge2"))
        assertNull(DevelopmentScope.developmentRepository("someone/Agentforge2"))
        assertNull(DevelopmentScope.developmentRepository("niknight1403/unapproved"))
        assertNull(DevelopmentScope.developmentRepository("github.com/niknight1403/Agentforge2"))
    }

    @Test
    fun linkCannotUseOtherHostOrSmuggleCredentials() {
        assertEquals("owner/repo", DevelopmentScope.inputRepository("https://github.com/owner/repo.git"))
        assertEquals("owner/repo", DevelopmentScope.inputRepository("owner/repo"))
        for (invalid in listOf(
            "http://github.com/owner/repo", "https://github.com.evil.test/owner/repo",
            "https://user@github.com/owner/repo", "https://github.com:443/owner/repo",
            "https://github.com/owner/repo?secret=1", "https://github.com/owner/repo/tree/main",
            "https://github.com/owner/repo%2Fchild",
        )) assertNull(invalid, DevelopmentScope.inputRepository(invalid))
    }

    @Test
    fun attachmentNamesDoNotCarryPathsOrKnownSecretFiles() {
        assertEquals("report-final.pdf", DevelopmentAttachment.safeName("../report final.PDF"))
        for (invalid in listOf(".env", ".env.txt", "secret.json", "tokens.log", "aws-credentials.yaml",
            "id_rsa.txt", "private_key.json", "cert.pem", "run.sh", "archive.zip")) {
            assertNull(invalid, DevelopmentAttachment.safeName(invalid))
        }
    }
}
