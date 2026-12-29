import org.gradle.api.tasks.SourceSetContainer

// Keep mechanical Minecraft API renames here, not copies of entire screens.
// Every generated variant is compiled and tested in CI. Edit src/main/java only.
@Suppress("UNCHECKED_CAST")
val target = extra["minecraftTarget"] as Map<String, String>
val generatedJava = layout.buildDirectory.dir("generated/sources/minecraft/java")
val generatedJustConfigApi = layout.buildDirectory.dir("generated/sources/justConfigApi/java")
fun Sync.prepare(source: String, target: Map<String, String>) {
    inputs.property("sourceStrategy", target.getValue("source_strategy"))
    inputs.property("screenEvent", target.getValue("screen_event"))
    inputs.file("gradle/compatibility.gradle.kts")
    from(source)
    filteringCharset = "UTF-8"
    filesMatching("**/DownloadHud.java") {
        val event = target.getValue("screen_event")
        filter { line: String -> line.replace("ScreenEvents.afterForeground(", "ScreenEvents.$event(") }
    }
    val strategy = target.getValue("source_strategy")
    if (strategy == "native_26_4") {
        // 26.4 keeps the mouse and the frame time inside the graphics object.
        val drawing = Regex("(void (?:extractRenderState|extractWidgetRenderState|extractContents)\\(GuiGraphicsExtractor graphics), int mouseX, int mouseY, float delta\\) \\{")
        val renames = mapOf(
            ".extractRenderState(graphics, mouseX, mouseY, delta)" to ".extractRenderState(graphics)",
            ".extractRenderState(graphics, DeltaTracker.ZERO)" to ".extractRenderState(graphics)",
            ".extractRenderState(graphics, deltaTracker)" to ".extractRenderState(graphics)",
            "GuiGraphicsExtractor graphics, DeltaTracker deltaTracker)" to "GuiGraphicsExtractor graphics)",
            "HudElement look = (graphics, delta) ->" to "HudElement look = graphics ->",
            "(openScreen, graphics, mouseX, mouseY, delta) ->" to "(openScreen, graphics) ->",
            "net.minecraft.client.renderer.RenderPipelines" to "net.minecraft.client.gui.GuiPipeline",
            "RenderPipelines.GUI_TEXTURED" to "GuiPipeline.TEXTURED",
            "button.visible = false;" to "button.setVisible(false);",
            "button.visible = i < strip.entries().size();" to "button.setVisible(i < strip.entries().size());",
            "!button.visible)" to "!button.isVisible())",
            ".isHoveredOrFocused()" to ".isHighlighted()",
            "narrationPriority()" to "narrationPriority(net.minecraft.client.gui.narration.NarrationTrigger trigger)"
        )
        filter { line: String -> renames.entries.fold(drawing.replace(line,
                "$1) { int mouseX = graphics.mouseX(), mouseY = graphics.mouseY(); float delta = graphics.partialTicks();")) {
            text, (from, to) -> text.replace(from, to) } }
    }
    if (strategy in setOf("legacy_render", "legacy_render_1_21_10")) {
        val renames = mapOf(
            "GuiGraphicsExtractor" to "GuiGraphics",
            "extractRenderState" to "render",
            "extractWidgetRenderState" to "renderWidget",
            "extractContents" to "renderContents",
            "graphics.text(" to "graphics.drawString(",
            "graphics.centeredText(" to "graphics.drawCenteredString(",
            "graphics.outline(" to "graphics.renderOutline(",
            "graphics.horizontalLine(" to "graphics.hLine(",
            "client.command.v2.ClientCommands" to "client.command.v2.ClientCommandManager",
            "client.keymapping.v1.KeyMappingHelper" to "client.keybinding.v1.KeyBindingHelper",
            "KeyMappingHelper.registerKeyMapping" to "KeyBindingHelper.registerKeyBinding"
        )
        filter { line: String -> renames.entries.fold(line) { text, (from, to) -> text.replace(from, to) } }
    }
    if (strategy == "legacy_render_1_21_10") {
        filter { line: String -> line.replace("Identifier", "ResourceLocation")
                .replace("graphics.renderOutline(", "graphics.submitOutline(")
                .replace("protected void renderContents(", "protected void renderWidget(") }
    }
}
val prepareMinecraftSources = tasks.register<Sync>("prepareMinecraftSources") {
    prepare("src/main/java", target)
    into(generatedJava)
}
val prepareJustConfigApi = tasks.register<Sync>("prepareJustConfigApi") {
    prepare("src/justConfigApi/java", target)
    into(generatedJustConfigApi)
}
extensions.getByType<SourceSetContainer>().named("main") {
    java.setSrcDirs(listOf(generatedJava))
}
extensions.getByType<SourceSetContainer>().named("justConfigApi") {
    java.setSrcDirs(listOf(generatedJustConfigApi))
}
tasks.named("compileJava") { dependsOn(prepareMinecraftSources) }
tasks.named("compileJustConfigApiJava") { dependsOn(prepareJustConfigApi) }
tasks.named("sourcesJar") { dependsOn(prepareMinecraftSources) }
