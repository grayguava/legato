package com.grayguava.legato.base

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpIpv4Test {

    private fun address(text: String): InetAddress = InetAddress.getByName(text)

    @Test fun ipv4OnlyDropsV6() {
        Http.ipv4Only = true
        val out = Http.overIpv4(listOf(address("2606:4700::6810:84e5"), address("142.250.86.68")))
        assertEquals(listOf(address("142.250.86.68")), out)
    }

    @Test fun ipv4OnlyKeepsV4WhenThereIsNoV6() {
        Http.ipv4Only = true
        val out = Http.overIpv4(listOf(address("142.250.86.68")))
        assertEquals(listOf(address("142.250.86.68")), out)
    }

    @Test fun withoutIpv4OnlyTheListPassesThrough() {
        Http.ipv4Only = false
        val all = listOf(address("2606:4700::6810:84e5"), address("142.250.86.68"))
        assertEquals(2, Http.overIpv4(all).size)
    }

    @Test fun withoutIpv4OnlyANoV6NameKeepsItsAnswer() {
        Http.ipv4Only = false
        val onlyV6 = listOf(address("2606:4700::6810:84e5"))
        assertEquals(1, Http.overIpv4(onlyV6).size)
        assertEquals(onlyV6[0], Http.overIpv4(onlyV6)[0])
    }

    @Test fun ipv4OnlyFallsBackWhenNoV4Exists() {
        Http.ipv4Only = true
        val onlyV6 = listOf(address("2606:4700::6810:84e5"))
        assertEquals(1, Http.overIpv4(onlyV6).size)
        assertEquals(onlyV6[0], Http.overIpv4(onlyV6)[0])
    }
}
