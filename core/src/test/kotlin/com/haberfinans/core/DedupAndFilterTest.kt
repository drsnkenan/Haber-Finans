package com.haberfinans.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupAndFilterTest {
    @Test fun sameStoryFromTwoSources() {
        assertTrue(Dedup.isSameStory("Merkez Bankası politika faizini yüzde 38'de sabit tuttu", "Merkez Bankası faizi yüzde 38'de sabit tuttu"))
        assertTrue(Dedup.isSameStory("SON DAKİKA: TCMB faiz kararını açıkladı", "TCMB faiz kararını açıkladı"))
    }

    @Test fun differentStories() {
        assertFalse(Dedup.isSameStory("Galatasaray deplasmanda kazandı", "Fenerbahçe evinde berabere kaldı"))
        assertFalse(Dedup.isSameStory("Dolar güne yükselişle başladı", "Altın güne düşüşle başladı"))
    }

    @Test fun keywordFilterIsTurkishInsensitive() {
        val kws = listOf("faiz kararı", "PPK", "TCMB", "politika faizi")
        assertTrue(KeywordFilter.matches("Merkez Bankası FAİZ KARARINI açıkladı", kws))
        assertTrue(KeywordFilter.matches("ppk toplantısı bugün", kws))
        assertFalse(KeywordFilter.matches("Borsa güne yükselişle başladı", kws))
        assertTrue(KeywordFilter.matches("BDDK yeni düzenleme yaptı", listOf("banka", "BDDK", "kredi", "mevduat")))
        assertTrue(KeywordFilter.matches("Bankaların kredi hacmi arttı", listOf("banka")))
        assertFalse(KeywordFilter.matches("Anadolu'da yeni kanal", listOf("banka")))
        assertFalse(KeywordFilter.matches("Merkez Bankası faizi sabit tuttu", listOf("banka"), listOf("Merkez Bankası")))
        assertTrue(KeywordFilter.matches("Merkez Bankası kararı sonrası bankalar kredi faizini düşürdü", listOf("banka"), listOf("Merkez Bankası")))
    }
}
