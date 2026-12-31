package io.github.rhythmcache.dioxamine.flash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashScriptParserTest {
    @Test
    fun parsesXiaomiStyleFlashAllScript() {
        val script =
            """
            #!/bin/sh
            fastboot $* getvar product 2>&1 | grep "^product: *alioth"
            if [ $? -ne 0 ] ; then echo "Missmatching image and device"; exit 1; fi
            fastboot $* flash xbl `dirname $0`/images/xbl.elf || { echo "Flash xbl error"; exit 1; }
            fastboot $* flash boot `dirname $0`/images/boot.img || exit 1
            fastboot $* erase metadata || exit 1
            fastboot $* set_active a
            fastboot $* reboot
            """.trimIndent()

        val steps = FlashScriptParser.parse(script)
        assertEquals(6, steps.size)
        assertEquals("alioth", (steps[0] as FlashStep.VerifyProduct).expectedPattern)
        assertEquals(
            FlashStep.Flash(steps[1].lineNumber, steps[1].rawLine, "xbl", "images/xbl.elf"),
            steps[1],
        )
        assertEquals(
            FlashStep.Flash(steps[2].lineNumber, steps[2].rawLine, "boot", "images/boot.img"),
            steps[2],
        )
        assertEquals("metadata", (steps[3] as FlashStep.Erase).partition)
        assertEquals("a", (steps[4] as FlashStep.SetActive).slot)
        assertEquals(null, (steps[5] as FlashStep.Reboot).target)
    }

    @Test
    fun parsesLineContinuationsChainedCommandsAndSlotAll() {
        val script =
            """
            set -e
            fastboot --slot=all \
              flash vbmeta "images/vbmeta.img"
            fastboot reboot fastboot && sleep 5
            fastboot flash system ./images/system.img
            """.trimIndent()

        val steps = FlashScriptParser.parse(script)
        assertEquals(5, steps.size)
        assertEquals("vbmeta_a", (steps[0] as FlashStep.Flash).partition)
        assertEquals("vbmeta_b", (steps[1] as FlashStep.Flash).partition)
        assertEquals("fastboot", (steps[2] as FlashStep.Reboot).target)
        assertEquals(5.0, (steps[3] as FlashStep.Sleep).seconds, 0.001)
        assertEquals("images/system.img", (steps[4] as FlashStep.Flash).imagePath)
    }

    @Test
    fun flagsUnsupportedZipFlashCommands() {
        val script = "fastboot -w update image-device.zip"
        val steps = FlashScriptParser.parse(script)
        assertTrue(steps.any { it is FlashStep.Unsupported })
        assertTrue(steps.any { it is FlashStep.Erase && it.partition == "userdata" })
    }

    @Test
    fun extractsDistinctReferencedImagePaths() {
        val script =
            """
            fastboot flash boot_a boot.img
            fastboot flash boot_b boot.img
            fastboot flash dtbo images/dtbo.img
            fastboot boot recovery.img
            """.trimIndent()

        val paths = FlashScriptParser.referencedImagePaths(FlashScriptParser.parse(script))
        assertEquals(listOf("boot.img", "images/dtbo.img", "recovery.img"), paths)
    }

    @Test
    fun parsesInlineThenFastbootCommand() {
        val script = """if [ -e `dirname $0`/images/cust.img ]; then fastboot $* flash cust `dirname $0`/images/cust.img; fi"""
        val steps = FlashScriptParser.parse(script)
        assertEquals(1, steps.size)
        val flash = steps[0] as FlashStep.Flash
        assertEquals("cust", flash.partition)
        assertEquals("images/cust.img", flash.imagePath)
    }

    @Test
    fun handlesSlotFlagWithAbSuffixWithoutDoubling() {
        val script =
            """
            fastboot --slot=all flash boot_ab images/boot.img
            fastboot --slot=a flash init_boot_ab images/init_boot.img
            """.trimIndent()
        val steps = FlashScriptParser.parse(script)
        assertEquals(3, steps.size)
        assertEquals("boot_a", (steps[0] as FlashStep.Flash).partition)
        assertEquals("boot_b", (steps[1] as FlashStep.Flash).partition)
        assertEquals("init_boot_a", (steps[2] as FlashStep.Flash).partition)
    }

    @Test
    fun parsesQuotedMultiProductRegex() {
        val script = """fastboot $* getvar product 2>&1 | grep -E "^product: *(onyx|onyx_in)$" || exit 1"""
        val steps = FlashScriptParser.parse(script)
        assertEquals(1, steps.size)
        assertEquals("(onyx|onyx_in)$", (steps[0] as FlashStep.VerifyProduct).expectedPattern)
    }

    @Test
    fun detectsBootloaderLockCommands() {
        val lockSteps = FlashScriptParser.parse("fastboot $* oem lock")
        val unlockSteps = FlashScriptParser.parse("fastboot $* flashing unlock")
        assertTrue(FlashScriptParser.containsBootloaderLock(lockSteps))
        assertTrue(!FlashScriptParser.containsBootloaderLock(unlockSteps))
    }
}
