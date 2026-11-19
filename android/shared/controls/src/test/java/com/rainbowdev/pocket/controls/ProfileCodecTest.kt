package com.rainbowdev.pocket.controls

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

/** A profile file: written key for key as the org.json code wrote it. */
class ProfileCodecTest {

    /** Every control type and a controller, as CustomInputProfileStore wrote them with org.json; the dial's types, the right mouse button and turbo came later. */
    private val written = """{"schemaVersion":6,"id":"g","name":"Golden",
        "canvas":{"widthUnits":12,"heightUnits":32,"snapUnits":0.25},
        "controls":[
          {"id":"k","type":"key","side":"left","bounds":{"x":0,"y":0,"width":4,"height":3.5},"text":"S","action":"S"},
          {"id":"d","type":"dpad","side":"left","bounds":{"x":0,"y":4,"width":9,"height":9},
           "assignments":{"northWest":null,"north":"I","northEast":null,"west":"J","centre":null,
             "east":"L","southWest":null,"south":"K","southEast":null},
           "centreOnLift":false,"centreOnSlide":true},
          {"id":"j","type":"joystick","side":"right","bounds":{"x":0,"y":0,"width":9,"height":9},
           "deadZone":0.2,"sensitivity":1.5,"responseCurve":0.8},
          {"id":"p","type":"paddle_button","side":"right","bounds":{"x":0,"y":10,"width":4,"height":4},"buttonIndex":1},
          {"id":"u","type":"paddle_button","side":"right","bounds":{"x":4,"y":10,"width":4,"height":4},"buttonIndex":0,"turbo":12},
          {"id":"t","type":"touchpad","side":"right","bounds":{"x":0,"y":14,"width":12,"height":16},
           "sensitivity":1.5,"acceleration":2},
          {"id":"m","type":"mouse_button","side":"right","bounds":{"x":0,"y":30,"width":6,"height":2}},
          {"id":"r","type":"mouse_button","side":"right","bounds":{"x":6,"y":30,"width":6,"height":2},"buttonIndex":1},
          {"id":"n","type":"dial","side":"left","bounds":{"x":0,"y":14,"width":9,"height":9}},
          {"id":"f","type":"dial_fire","side":"left","bounds":{"x":0,"y":24,"width":4,"height":4}}
        ],
        "controller":{"buttons":{"a":{"fire":0},"x":{"key":"SPC"}},
          "dpad":{"mode":"keys","keys":{"north":"I"}},
          "leftStick":{"mode":"joystick","deadZone":0.2,"sensitivity":1.5,"responseCurve":0.8},
          "rightStick":{"mode":"none"}}}"""

    @Test
    fun aProfileIsWrittenBackAsItWasWritten() {
        val again = ProfileCodec.encode(ProfileCodec.decode(written))
        assertEquals(numbersAsFloats(Json.parseToJsonElement(written)), numbersAsFloats(again))
    }

    /** org.json wrote 12 where kotlinx writes 12.0, and a stick's 0.2f as 0.2000000029…: the same Float. */
    private fun numbersAsFloats(e: JsonElement): JsonElement = when (e) {
        is JsonObject -> JsonObject(e.mapValues { (_, v) -> numbersAsFloats(v) })
        is JsonArray -> JsonArray(e.map(::numbersAsFloats))
        JsonNull -> e
        is JsonPrimitive -> if (e.isString) e else e.floatOrNull?.let(::JsonPrimitive) ?: e
    }
}
