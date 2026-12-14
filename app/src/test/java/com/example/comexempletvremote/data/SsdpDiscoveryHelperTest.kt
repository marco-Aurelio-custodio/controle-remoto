package com.example.comexempletvremote.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SsdpDiscoveryHelperTest {

    @Test
    fun `isSamsungReply matches Samsung or Tizen case insensitively`() {
        assertTrue(SsdpDiscoveryHelper.isSamsungReply("SERVER: Samsung/1.0 UPnP/1.0"))
        assertTrue(SsdpDiscoveryHelper.isSamsungReply("SERVER: Tizen/7.0 UPnP/1.0"))
        assertTrue(SsdpDiscoveryHelper.isSamsungReply("ST: urn:samsung.com:device:RemoteControlReceiver:1"))
        assertFalse(SsdpDiscoveryHelper.isSamsungReply("SERVER: Linux/3.14 UPnP/1.0"))
    }

    @Test
    fun `extractSubnetPrefix returns first three octets`() {
        assertEquals("192.168.1", SsdpDiscoveryHelper.extractSubnetPrefix("192.168.1.42"))
        assertNull(SsdpDiscoveryHelper.extractSubnetPrefix(null))
        assertNull(SsdpDiscoveryHelper.extractSubnetPrefix(""))
        assertNull(SsdpDiscoveryHelper.extractSubnetPrefix("localhost"))
    }

    @Test
    fun `pickPreferredWifiAddress prioritizes wlan over vpn and cellular`() {
        val candidates = listOf(
            LocalIpv4Candidate("rmnet_data0", "10.10.0.2"),
            LocalIpv4Candidate("tun0", "10.8.0.5"),
            LocalIpv4Candidate("wlan0", "192.168.1.19"),
        )
        assertEquals("192.168.1.19", SsdpDiscoveryHelper.pickPreferredWifiAddress(candidates))
        assertNull(SsdpDiscoveryHelper.pickPreferredWifiAddress(emptyList()))
    }
}
