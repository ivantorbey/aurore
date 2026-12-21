package com.ivantorbey.aurore.shared

/**
 * Contrat de communication téléphone ↔ montre (Wearable Message API).
 *
 * Chaque message porte en charge utile un identifiant de message (UTF-8) ; la montre répond
 * immédiatement sur [PATH_ACK] avec le même identifiant. Le téléphone considère un ordre comme
 * livré uniquement à réception de cet accusé.
 *
 * Ce fichier est la seule chose que les deux apps doivent partager : le changer impose de
 * réinstaller la montre, donc on n'y touche que si c'est indispensable.
 */
object AuroreProtocol {
    /** Lance la séquence de vibration progressive (idempotent). */
    const val PATH_START = "/aurore/start"

    /** Arrête immédiatement toute alerte sur la montre. */
    const val PATH_STOP = "/aurore/stop"

    /** Fait sonner la montre 30 s (rupture de connexion). */
    const val PATH_RING = "/aurore/ring"

    /** Battement de cœur pendant une alerte. Si la montre n'alerte pas, il la (re)lance. */
    const val PATH_HEARTBEAT = "/aurore/heartbeat"

    /** Courte vibration de test depuis les réglages. */
    const val PATH_TEST = "/aurore/test"

    /** Accusé de réception envoyé par la montre. */
    const val PATH_ACK = "/aurore/ack"

    /** Préfixe commun, utilisé par le filtre d'intent de la montre. */
    const val PATH_PREFIX = "/aurore"

    /** Capacité déclarée par l'app montre (res/values/wear.xml). */
    const val CAPABILITY_WATCH = "aurore_watch"

    const val ACK_TIMEOUT_MS = 5_000L
    const val HEARTBEAT_INTERVAL_MS = 10_000L

    /** Sans battement de cœur pendant ce délai, la montre considère la liaison rompue. */
    const val HEARTBEAT_LOSS_MS = 30_000L

    /** Durée de la sonnerie de rupture, sur les deux appareils. */
    const val RING_DURATION_MS = 30_000L

    /** Plafond de sécurité : la montre s'arrête seule passé ce délai (téléphone planté…). */
    const val WATCH_SAFETY_CAP_MS = 15 * 60 * 1000L
}

/**
 * Charge utile de chaque message : l'alerte concernée et un identifiant unique de message,
 * renvoyé tel quel dans l'accusé de réception.
 */
data class AurorePayload(val alertId: String, val messageId: String) {
    fun encode(): ByteArray = "$alertId|$messageId".toByteArray(Charsets.UTF_8)

    companion object {
        fun decode(bytes: ByteArray?): AurorePayload? {
            val parts = bytes?.toString(Charsets.UTF_8)?.split('|') ?: return null
            if (parts.size != 2 || parts.any { it.isBlank() }) return null
            return AurorePayload(parts[0], parts[1])
        }
    }
}
