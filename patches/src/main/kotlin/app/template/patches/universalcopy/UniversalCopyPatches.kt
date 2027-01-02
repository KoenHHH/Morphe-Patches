package app.template.patches.universalcopy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.template.patches.shared.addPanelLayout
import app.template.patches.shared.child

private fun compatibility(type: ApkFileType) = Compatibility(
    name = "Universal Copy",
    packageName = "com.camel.corp.universalcopy",
    apkFileType = type,
    appIconColor = 0x3F51B5,
    targets = listOf(AppTarget(version = "8.0.2"))
)

private val COMPATIBILITY_XAPK = compatibility(ApkFileType.XAPK)
private val COMPATIBILITY_APKM = compatibility(ApkFileType.APKM)

private object MainApplicationOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/camel/corp/universalcopy/MainApplication;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf()
)

private val hookPatch = bytecodePatch {
    extendWith("extensions/extension.mpe")

    execute {
        MainApplicationOnCreateFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, Lapp/template/extension/Morphe;->init(Landroid/app/Application;)V"
        )
    }
}

private val menuPatch = resourcePatch {
    dependsOn(hookPatch)

    execute {
        addPanelLayout(get("res/layout/morphe_panel.xml"))
        document("res/xml/preferences.xml").use { document ->
            // The empty screen is decoded without the namespace, so declare it.
            document.documentElement.setAttribute("xmlns:android", "http://schemas.android.com/apk/res/android")

            // The app adds its own entries in code, so a high order keeps this one at the bottom.
            document.documentElement.child(
                "Preference",
                "android:layout" to "@layout/morphe_panel",
                "android:order" to "100000",
                "android:selectable" to "false"
            )
        }
    }
}

@Suppress("unused")
val universalCopyAmoledPatch = resourcePatch(
    name = "AMOLED Black Theme",
    description = "Makes the dark theme pure black, with a switch in the KH Patches section of the settings.",
    default = true
) {
    compatibleWith(COMPATIBILITY_XAPK, COMPATIBILITY_APKM)
    dependsOn(menuPatch)

    execute {
        document("res/values/strings.xml").use { document ->
            document.documentElement.child("string", "name" to "morphe_amoled_colors").textContent =
                "uc_background,uc_surface,uc_surface_dim,uc_surface_container_lowest,uc_surface_container," +
                    "uc_surface_container_low=ff0d0d0d,uc_surface_container_high=ff161616," +
                    "uc_surface_container_highest=ff1f1f1f,darkBlue,colorPrimaryForDarkMode"
        }
        document("res/values/styles.xml").use { document ->
            // No window background here: it would cover the transparent copy overlay.
            val theme = document.documentElement.child("style", "name" to "MorpheAmoled", "parent" to "")
            theme.child("item", "name" to "android:colorBackground").textContent = "#ff000000"
            // Otherwise raised bars, such as the bottom bar, get tinted with the accent color.
            theme.child("item", "name" to "elevationOverlayEnabled").textContent = "false"
        }
    }
}

@Suppress("unused")
val universalCopyAccentPatch = resourcePatch(
    name = "Accent Color",
    description = "Adds an accent color picker to the KH Patches section of the settings.",
    default = true
) {
    compatibleWith(COMPATIBILITY_XAPK, COMPATIBILITY_APKM)
    dependsOn(menuPatch)

    execute {
        document("res/values/strings.xml").use { document ->
            document.documentElement.child("string", "name" to "morphe_accent").textContent = "uc"
        }
    }
}
