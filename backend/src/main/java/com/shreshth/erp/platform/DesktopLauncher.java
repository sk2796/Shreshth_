package com.shreshth.erp.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.net.URI;

@Component
public class DesktopLauncher {

    private static final Logger log = LoggerFactory.getLogger(DesktopLauncher.class);

    private final PlatformProperties properties;
    private final Environment environment;
    private final ConfigurableApplicationContext context;
    private final CloudSyncService cloudSyncService;
    private final BackupService backupService;

    public DesktopLauncher(
            PlatformProperties properties,
            Environment environment,
            ConfigurableApplicationContext context,
            CloudSyncService cloudSyncService,
            BackupService backupService
    ) {
        this.properties = properties;
        this.environment = environment;
        this.context = context;
        this.cloudSyncService = cloudSyncService;
        this.backupService = backupService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (!properties.isDesktopMode() || GraphicsEnvironment.isHeadless()) {
            return;
        }
        String port = environment.getProperty("local.server.port", "8080");
        String url = "http://localhost:" + port;
        openBrowser(url);
        installTrayIcon(url);
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ex) {
            log.warn("Could not open browser automatically: {}", ex.getMessage());
        }
    }

    private void installTrayIcon(String url) {
        if (!SystemTray.isSupported()) {
            return;
        }
        try {
            PopupMenu menu = new PopupMenu();

            MenuItem openItem = new MenuItem("Open Shreshth ERP");
            openItem.addActionListener(_ -> openBrowser(url));

            MenuItem syncItem = new MenuItem("Sync to Cloud Now");
            syncItem.addActionListener(_ -> Thread.startVirtualThread(cloudSyncService::triggerSync));

            MenuItem backupItem = new MenuItem("Backup Database Now");
            backupItem.addActionListener(_ -> Thread.startVirtualThread(() -> backupService.createBackup("DESKTOP_TRAY")));

            MenuItem quitItem = new MenuItem("Quit & Shutdown");
            quitItem.addActionListener(_ -> {
                int code = SpringApplication.exit(context, () -> 0);
                System.exit(code);
            });

            menu.add(openItem);
            menu.add(syncItem);
            menu.add(backupItem);
            menu.addSeparator();
            menu.add(quitItem);

            Image icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = (Graphics2D) icon.getGraphics();
            g.setColor(new Color(180, 83, 9));
            g.fillRoundRect(1, 1, 14, 14, 4, 4);
            g.setColor(Color.WHITE);
            g.drawString("S", 4, 12);
            g.dispose();

            TrayIcon trayIcon = new TrayIcon(icon, "Shreshth Agro ERP", menu);
            trayIcon.setImageAutoSize(true);
            trayIcon.addActionListener(_ -> openBrowser(url));
            SystemTray.getSystemTray().add(trayIcon);
        } catch (Exception ex) {
            log.warn("Could not initialize system tray icon: {}", ex.getMessage());
        }
    }
}
