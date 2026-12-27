package com.codeforge.plugin.rest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HttpFileTest {

    @Test
    fun `Anfragen, Variablen, Header und Body`() {
        val text = """
            @host = https://api.example.com
            @base = {{host}}/v1
            @token = abc

            ### Benutzer holen
            GET {{base}}/users/1
            Authorization: Bearer {{token}}

            ### Anlegen
            POST {{base}}/users
            Content-Type: application/json

            {"name": "Ada"}

            ###
            https://example.org/ping
        """.trimIndent()
        val r = HttpFile.parse(text)
        assertEquals(3, r.size)
        assertEquals("Benutzer holen", r[0].name)
        assertEquals("https://api.example.com/v1/users/1", r[0].url)
        assertEquals("Bearer abc" , r[0].headers.single().second)
        assertNull(r[0].body)
        assertEquals("POST", r[1].method)
        assertEquals("{\"name\": \"Ada\"}", r[1].body)
        assertEquals("GET", r[2].method)
        assertEquals("https://example.org/ping", r[2].url)
    }

    @Test
    fun `JSON wird eingerückt`() {
        assertEquals("{\n  \"a\": 1,\n  \"b\": [\n    \"x,y\"\n  ]\n}", HttpFile.prettyJson("""{"a":1,"b":["x,y"]}"""))
        assertEquals("kein json", HttpFile.prettyJson("kein json"))
    }
}

class HttpEnvTest {
    @org.junit.Test
    fun environmentsSystemVarsAndCurl() {
        val envs = HttpFile.parseEnvironments("""{"dev":{"host":"http://localhost"},"prod":{"host":"https://api"}}""", """{"dev":{"token":"geheim"}}""")
        org.junit.Assert.assertEquals(mapOf("host" to "http://localhost", "token" to "geheim"), envs["dev"])
        val text = "@path = /v1\nGET {{host}}{{path}}?id={{\$randomInt 5 6}}\nAuthorization: Bearer {{token}}\n"
        val r = HttpFile.parse(text, envs.getValue("dev")).single()
        org.junit.Assert.assertEquals("http://localhost/v1?id=5", r.url)
        org.junit.Assert.assertEquals("Authorization" to "Bearer geheim", r.headers.single())
        org.junit.Assert.assertTrue(HttpFile.substitute("{{\$guid}}", emptyMap()).length == 36)
        org.junit.Assert.assertEquals(
            "curl -X GET 'http://localhost/v1?id=5' \\\n  -H 'Authorization: Bearer geheim'",
            HttpFile.toCurl(r),
        )
    }
}
