package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.survival.model.ArmorMaterialTier
import com.example.survival.model.RemotePlayerState
import com.example.survival.model.SnakePoint
import com.example.survival.multiplayer.DiscoveredLanRoom
import com.example.survival.multiplayer.LanMultiplayerTransport
import com.example.survival.multiplayer.MultiplayerCodec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun readStringFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Snake World", appName)
    }

    @Test
    fun lanMultiplayer_hostClientLoopbackExchangeAndDisconnect() {
        val host = LanMultiplayerTransport()
        val client = LanMultiplayerTransport()

        val clientReceivedWelcome = CountDownLatch(1)
        val clientReceivedHostClose = CountDownLatch(1)
        val hostReceivedHello = CountDownLatch(1)
        var assignedName = ""

        val hostResult = host.startHost(
            preferredPort = 0,
            enableBeacon = false,
            listener = object : LanMultiplayerTransport.HostListener {
                override fun onClientConnected(clientId: String) = Unit

                override fun onHostMessage(clientId: String, msg: JSONObject) {
                    if (msg.optString("type") == "HELLO") {
                        hostReceivedHello.countDown()
                        val remote = RemotePlayerState(
                            playerId = "p2",
                            name = "Друг",
                            colorArgb = 0xFF4FB3E8.toInt(),
                            snakePoints = listOf(SnakePoint(1f, 2f)),
                            armorTier = ArmorMaterialTier.IRON
                        )
                        host.sendToClient(clientId, JSONObject().apply {
                            put("type", "WELCOME")
                            put("player", MultiplayerCodec.encodePlayerState(remote))
                        })
                    }
                }

                override fun onClientDisconnected(clientId: String) = Unit

                override fun currentRoomBeaconSnapshot(): DiscoveredLanRoom? = null
            }
        )

        assertTrue(hostResult.isSuccess)
        val port = hostResult.getOrThrow()

        client.connectToHost("127.0.0.1", port, object : LanMultiplayerTransport.ClientListener {
            override fun onConnected() {
                client.sendFromClient(JSONObject().put("type", "HELLO").put("name", "Друг"))
            }

            override fun onClientMessage(msg: JSONObject) {
                if (msg.optString("type") == "WELCOME") {
                    val decoded = MultiplayerCodec.decodePlayerState(msg.getJSONObject("player"))
                    assignedName = decoded.name
                    assertEquals(ArmorMaterialTier.IRON, decoded.armorTier)
                    clientReceivedWelcome.countDown()
                }
            }

            override fun onDisconnected(reason: String, hostInitiated: Boolean) {
                if (hostInitiated) clientReceivedHostClose.countDown()
            }
        })

        assertTrue(hostReceivedHello.await(3, TimeUnit.SECONDS))
        assertTrue(clientReceivedWelcome.await(3, TimeUnit.SECONDS))
        assertEquals("Друг", assignedName)

        // Closing Host cleanly notifies client with HOST_CLOSING
        host.stopAll(sendHostClosing = true)
        assertTrue(clientReceivedHostClose.await(3, TimeUnit.SECONDS))

        client.release()
        host.release()
    }
}
