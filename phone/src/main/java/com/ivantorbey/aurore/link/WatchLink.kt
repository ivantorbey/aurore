package com.ivantorbey.aurore.link

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.ivantorbey.aurore.shared.AurorePayload
import com.ivantorbey.aurore.shared.AuroreProtocol
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Liaison avec la montre : envoi d'ordres avec accusé de réception et nouvelles tentatives,
 * et suivi de la joignabilité (capacité « aurore_watch »).
 */
class WatchLink(context: Context) {

    private val messages = Wearable.getMessageClient(context)
    private val capabilities = Wearable.getCapabilityClient(context)
    private val pendingAcks = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private val _reachable = MutableStateFlow<Boolean?>(null)

    /** null = inconnu, true = au moins une montre Aurore joignable. */
    val reachable: StateFlow<Boolean?> = _reachable.asStateFlow()

    private val ackListener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
        if (event.path == AuroreProtocol.PATH_ACK) {
            AurorePayload.decode(event.data)?.let { pendingAcks.remove(it.messageId)?.complete(Unit) }
        }
    }

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info: CapabilityInfo ->
        _reachable.value = info.nodes.isNotEmpty()
    }

    init {
        messages.addListener(ackListener)
        capabilities.addListener(capabilityListener, AuroreProtocol.CAPABILITY_WATCH)
    }

    suspend fun refreshReachable(): Boolean = watchNodes().isNotEmpty().also { _reachable.value = it }

    private suspend fun watchNodes(): Set<Node> = runCatching {
        capabilities.getCapability(AuroreProtocol.CAPABILITY_WATCH, CapabilityClient.FILTER_REACHABLE)
            .await().nodes
    }.getOrElse {
        Log.w(TAG, "Capacité montre illisible : ${it.message}") // pas de pile : appelé toutes les 10 s
        emptySet()
    }

    /**
     * Envoie [path] à toutes les montres Aurore joignables. Renvoie true dès qu'une montre a
     * accusé réception ; sinon réessaie jusqu'à [attempts] fois.
     */
    suspend fun send(path: String, alertId: String, attempts: Int = 3): Boolean {
        repeat(attempts) { attempt ->
            val nodes = watchNodes()
            _reachable.value = nodes.isNotEmpty()
            for (node in nodes) {
                if (sendOnce(node, path, alertId)) return true
            }
            if (attempt < attempts - 1) delay(RETRY_PAUSE_MS)
        }
        Log.i(TAG, "Aucun accusé pour $path après $attempts tentative(s)")
        return false
    }

    private suspend fun sendOnce(node: Node, path: String, alertId: String): Boolean {
        val payload = AurorePayload(alertId, UUID.randomUUID().toString())
        val ack = CompletableDeferred<Unit>()
        pendingAcks[payload.messageId] = ack
        return try {
            messages.sendMessage(node.id, path, payload.encode()).await()
            withTimeoutOrNull(AuroreProtocol.ACK_TIMEOUT_MS) { ack.await() } != null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Envoi $path vers ${node.displayName} impossible", e)
            false
        } finally {
            pendingAcks.remove(payload.messageId)
        }
    }

    private companion object {
        const val TAG = "WatchLink"
        const val RETRY_PAUSE_MS = 1_000L
    }
}
