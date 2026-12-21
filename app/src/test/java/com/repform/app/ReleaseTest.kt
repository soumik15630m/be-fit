package com.repform.app

import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    @Test fun releaseValidation(){
        val json="""{"draft":false,"prerelease":false,"tag_name":"v1.1.0","assets":[{"name":"Repform-2.apk","browser_download_url":"https://github.com/$REPO/releases/download/v1.1.0/Repform-2.apk","digest":"sha256:${"a".repeat(64)}"}]}"""
        assertEquals(2,parseRelease(json)?.code)
        assertThrows(Exception::class.java){parseRelease(json.replace("github.com","example.org"))}
        assertThrows(Exception::class.java){parseRelease(json.replace("sha256","md5"))}
        assertNull(parseRelease(json.replace("false","true")))
    }
}
