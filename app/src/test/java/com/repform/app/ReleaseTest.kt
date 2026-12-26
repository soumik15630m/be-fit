package com.repform.app

import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    @Test fun resumeOnlyAppendsTheExpectedRange(){
        assertTrue(resumeAllowed(100,500,206,"bytes 100-499/500"))
        assertFalse(resumeAllowed(100,500,200,null))
        assertThrows(Exception::class.java){resumeAllowed(100,500,206,"bytes 99-499/500")}
        assertThrows(Exception::class.java){resumeAllowed(0,500,206,null)}
        assertEquals(1400L,Release(5,"1.4.0","","",500,"").spaceEstimate(100))
    }
    @Test fun releaseValidation(){
        val json="""{"draft":false,"prerelease":false,"tag_name":"v1.1.0","assets":[{"name":"Repform-2.apk","browser_download_url":"https://github.com/$REPO/releases/download/v1.1.0/Repform-2.apk","digest":"sha256:${"a".repeat(64)}"}]}"""
        assertEquals(2,parseRelease(json)?.code)
        val withWatch=json.replace("[{","[{\"name\":\"Repform-Wear-2.apk\"},{")
        assertEquals(2,parseRelease(withWatch)?.code)
        assertNull(parseRelease(json.replace("Repform-2.apk","Repform-Wear-2.apk")))
        val metadata=json.replace("\"assets\"","\"body\":\"What's new\",\"assets\"").replace("\"digest\"","\"size\":12000,\"digest\"")
        assertEquals("What's new",parseRelease(metadata)?.notes)
        assertEquals(12000L,parseRelease(metadata)?.bytes)
        assertThrows(Exception::class.java){parseRelease(metadata.replace("12000","150000001"))}
        assertThrows(Exception::class.java){parseRelease(json.replace("github.com","example.org"))}
        assertThrows(Exception::class.java){parseRelease(json.replace("sha256","md5"))}
        assertNull(parseRelease(json.replace("false","true")))
    }
}
