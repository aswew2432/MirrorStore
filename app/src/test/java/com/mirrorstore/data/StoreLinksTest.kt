package com.mirrorstore.data

import com.mirrorstore.download.DownloadNames
import com.mirrorstore.web.StoreLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreLinksTest {
    @Test fun buildsOnlyApkMirrorsOwnSearchUrl() {
        assertEquals("https://www.apkmirror.com/?s=Caf%C3%A9+%26+maps", StoreLinks.search(" Café & maps "))
    }

    @Test fun validatesActualHttpsHostNotTextInUrl() {
        assertTrue(StoreLinks.isCatalogLink("https://www.apkmirror.com/apk/example/"))
        assertTrue(StoreLinks.isDownloadLink("https://download.apkmirror.com/file.apk"))
        assertFalse(StoreLinks.isCatalogLink("https://www.apkmirror.com@other.example/"))
        assertFalse(StoreLinks.isDownloadLink("https://apkmirror.com.other.example/file.apk"))
        assertFalse(StoreLinks.isCatalogLink("http://www.apkmirror.com/"))
        assertFalse(StoreLinks.isCatalogLink("https://www.apkmirror.com:8080/"))
        assertFalse(StoreLinks.isRemoteCatalog("https://download.apkmirror.com/catalog.json"))
        assertTrue(StoreLinks.isRemoteCatalog("https://example.org/catalog.json"))
    }

    @Test fun namesOnlyInstallerFormatsFromCallback() {
        assertEquals("Café release.apkm", DownloadNames.guess("https://download.apkmirror.com/get?id=1",
            "attachment; filename*=UTF-8''Caf%C3%A9%20release.apkm", "application/octet-stream"))
        assertEquals("package.apk", DownloadNames.guess("https://download.apkmirror.com/get", null, "application/vnd.android.package-archive"))
        assertNull(DownloadNames.guess("https://www.apkmirror.com/page", "attachment; filename=page.html", "text/html"))
    }
}
