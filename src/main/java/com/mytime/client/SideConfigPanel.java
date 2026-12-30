package com.mytime.client;

import com.mytime.util.SideConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Mekanism-style per-face input/output config overlay.
 *
 * <p>Opened with the "面配置" button in the panel header. The first row switches the
 * channel (能量 / 物品 / 流体, only the channels the machine supports are shown); the six
 * buttons below are the six faces (上 北 东 / 下 南 西). Clicking a face cycles
 * 双向 -> 输入 -> 输出 -> 关闭.</p>
 */
public final class SideConfigPanel {
    public interface Host {
        int getSideMask(int channel);

        /** Channels supported by this machine, e.g. {0,1,2}. */
        int[] getChannels();

        void sendSideButton(int channel, Direction side);
    }

    private static final Direction[] FACE_GRID = {
            Direction.UP, Direction.NORTH, Direction.EAST,
            Direction.DOWN, Direction.SOUTH, Direction.WEST
    };
    private static final String[] MODE_KEYS = {"none", "in", "out", "both"};
    private static final ChatFormatting[] MODE_FORMATS = {
            ChatFormatting.GRAY, ChatFormatting.GREEN, ChatFormatting.GOLD, ChatFormatting.AQUA
    };

    public static final int WIDTH = 132;
    public static final int HEIGHT = 68;

    private final Host host;
    private final int x;
    private final int y;
    private boolean open;
    private int activeChannel;
    private Button toggleButton;
    private final Button[] tabButtons = new Button[SideConfig.CHANNEL_COUNT];
    private final Button[] faceButtons = new Button[6];
    private final List<Button> panelButtons = new ArrayList<>();

    public SideConfigPanel(int x, int y, Host host) {
        this.x = x;
        this.y = y;
        this.host = host;
        this.activeChannel = host.getChannels().length > 0 ? host.getChannels()[0] : SideConfig.CHANNEL_ENERGY;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
    }

    /** Creates and registers all widgets. Call from Screen#init. */
    public void init(int toggleX, int toggleY, Consumer<Button> addWidget) {
        toggleButton = Button.builder(Component.translatable("gui.mytime.side_config"), button -> {
                    open = !open;
                    updateVisibility();
                })
                .bounds(toggleX, toggleY, 50, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.mytime.side_config.tooltip")))
                .build();
        addWidget.accept(toggleButton);

        int[] channels = host.getChannels();
        for (int channel : channels) {
            tabButtons[channel] = Button.builder(channelName(channel), button -> {
                        activeChannel = channel;
                        tick();
                    })
                    .bounds(x + 3 + channel * 42, y + 2, 40, 13)
                    .build();
            panelButtons.add(tabButtons[channel]);
            addWidget.accept(tabButtons[channel]);
        }

        for (int i = 0; i < 6; i++) {
            final Direction face = FACE_GRID[i];
            int col = i % 3;
            int row = i / 3;
            faceButtons[i] = Button.builder(Component.empty(), button -> host.sendSideButton(activeChannel, face))
                    .bounds(x + 3 + col * 42, y + 19 + row * 17, 40, 15)
                    .build();
            panelButtons.add(faceButtons[i]);
            addWidget.accept(faceButtons[i]);
        }
        updateVisibility();
        tick();
    }

    private static MutableComponent channelName(int channel) {
        return Component.translatable("gui.mytime.channel." + switch (channel) {
            case SideConfig.CHANNEL_ITEM -> "item";
            case SideConfig.CHANNEL_FLUID -> "fluid";
            default -> "energy";
        });
    }

    private void updateVisibility() {
        for (Button button : panelButtons) {
            button.visible = open;
        }
    }

    /** Called every client tick to refresh button labels from synced data. */
    public void tick() {
        if (toggleButton != null) {
            toggleButton.setMessage(Component.translatable(open ? "gui.mytime.side_config.open" : "gui.mytime.side_config")
                    .withStyle(open ? ChatFormatting.AQUA : ChatFormatting.WHITE));
        }
        if (!open) {
            return;
        }
        for (int channel : host.getChannels()) {
            Button tab = tabButtons[channel];
            if (tab != null) {
                tab.setMessage(channelName(channel).withStyle(channel == activeChannel ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
            }
        }
        int mask = host.getSideMask(activeChannel);
        for (int i = 0; i < 6; i++) {
            Direction face = FACE_GRID[i];
            int mode = SideConfig.getMode(mask, face);
            MutableComponent label = Component.translatable("gui.mytime.face." + face.getName())
                    .append(" ")
                    .append(Component.translatable("gui.mytime.mode." + MODE_KEYS[mode]));
            faceButtons[i].setMessage(label.withStyle(MODE_FORMATS[mode]));
        }
    }

    /** Draws the overlay background; call from Screen#renderBg after the normal panel. */
    public void renderBackground(GuiGraphics graphics) {
        if (!open) {
            return;
        }
        graphics.fill(x - 2, y - 2, x + WIDTH + 2, y + HEIGHT + 2, 0xFF05070B);
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF101823);
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + HEIGHT - 1, 0xFF1B2638);
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + 3, 0xFF38BDF8);
    }

    /** Draws the hint line; call from Screen#renderLabels after the normal labels. */
    public void renderLabels(GuiGraphics graphics, net.minecraft.client.gui.Font font, int leftPos, int topPos) {
        if (!open) {
            return;
        }
        // Screen#renderLabels draws in GUI-relative coordinates, while x/y are stored in screen coordinates.
        graphics.drawCenteredString(font, Component.translatable("gui.mytime.side_config.hint"),
                x - leftPos + WIDTH / 2, y - topPos + HEIGHT - 12, 0xFF8FA3BF);
    }
}