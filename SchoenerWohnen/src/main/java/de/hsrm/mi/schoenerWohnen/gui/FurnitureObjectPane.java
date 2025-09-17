package de.hsrm.mi.schoenerWohnen.gui;

import java.util.List;

import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Popup;

public class FurnitureObjectPane extends Pane {

    public FurnitureObjectPane() {
        this.getStyleClass().add("pane-style");

        Button chairButton = new Button();
        setIcon(chairButton, "/img/icons/Chair.png");

        Button couchButton = new Button();
        setIcon(couchButton, "/img/icons/Couch.png");

        Button bedButton = new Button();
        setIcon(bedButton, "/img/icons/Bed.png");
        Button tableButton = new Button();
        setIcon(tableButton, "/img/icons/Table.png");

        List<Button> furnitureButtons = List.of(chairButton, couchButton, bedButton, tableButton);

        // hier setzen wir groesse fur furniture buttons
        furnitureButtons.forEach(btn -> {
            btn.setPrefSize(80, 80);
            btn.getStyleClass().add("tool-button");
        });

        VBox furnitureBox = new VBox(15, chairButton, couchButton, bedButton, tableButton);
        furnitureBox.setPadding(new Insets(20));
        furnitureBox.setPrefWidth(200);
        furnitureBox.setAlignment(javafx.geometry.Pos.CENTER);

        getChildren().add(furnitureBox);

        // hier erstellen wir ein Popup mit verschiedenen Möbelstücken
        // die Zahl (count) bestimmt, wie viele Varianten angezeigt werden
        Popup chairPopup = createImagePopup("/img/FurnitureObjektsPane/Stuhl/Stuhl", 3);
        Popup sofaPopup = createImagePopup("/img/FurnitureObjektsPane/Sofa_Sessel/Sofa", 5);
        Popup bedPopup = createImagePopup("/img/FurnitureObjektsPane/Bett/Bett", 6);
        Popup tablePopup = createImagePopup("/img/FurnitureObjektsPane/Tisch/Tisch", 3);

        // Event Listener: beim Klick wird das Popup neben dem Button angezeigt
        chairButton.setOnAction(e -> togglePopupWithStyle(chairPopup, chairButton, -100));
        couchButton.setOnAction(e -> togglePopupWithStyle(sofaPopup, couchButton, -100));
        bedButton.setOnAction(e -> togglePopupWithStyle(bedPopup, bedButton, -100));
        tableButton.setOnAction(e -> togglePopupWithStyle(tablePopup, tableButton, -100));

    }

    // diese Methode erstellt ein Popup mit mehreren Bild-Buttons
    // basePath = Bildpfad ohne Nummer, count = wie viele Varianten
    private Popup createImagePopup(String basePath, int count) {
        Popup popup = new Popup();
        VBox box = new VBox(5);

        box.getStyleClass().add("pop-up-background");

        for (int i = 1; i <= count; i++) {
            String path = basePath + i + ".png";
            Image img = new Image(getClass().getResourceAsStream(path));
            ImageView iv = new ImageView(img);
            iv.setFitWidth(80);
            iv.setFitHeight(80);

            Button btn = new Button();
            btn.setGraphic(iv);
            btn.getStyleClass().add("pop-up-button");

            // Drag & Drop starten (Möbel auf Canvas ziehen)
            btn.setOnDragDetected(ev -> {
                Dragboard db = btn.startDragAndDrop(TransferMode.COPY); // ein Buffer für Drag & Drop
                ClipboardContent cc = new ClipboardContent(); // die Infos, die man überträgt (hier der Bildpfad)
                cc.putString(path); // Identifikator ablegen
                db.setContent(cc);

                // // Schöne transparente Vorschau beim Ziehen
                SnapshotParameters sp = new SnapshotParameters();
                sp.setFill(Color.TRANSPARENT);
                db.setDragView(iv.snapshot(sp, null));
                ev.consume();
            });

            // ein kleines Preview-Bild beim Ziehen
            btn.setOnAction(e -> {
                System.out.println("Gewählt: " + path);
                popup.hide();
            });
            box.getChildren().add(btn);
        }
        popup.getContent().add(box);
        return popup;
    }

    // setzt ein Icon-Bild auf einen Button
    private void setIcon(Button button, String iconPath) {
        Image icon = new Image(getClass().getResourceAsStream(iconPath));
        ImageView view = new ImageView(icon);
        view.setFitWidth(40);
        view.setFitHeight(40);
        button.setGraphic(view);
    }

    // zeigt oder versteckt ein Popup mit Style-Änderung am Button
    private void togglePopupWithStyle(Popup popup, Button button, double xOffset) {
        if (!popup.isShowing()) {
            Bounds bounds = button.localToScreen(button.getBoundsInLocal());
            popup.show(button, bounds.getMinX() + xOffset, bounds.getMinY());
            button.getStyleClass().add("active-tool");
            popup.setOnHidden(e -> button.getStyleClass().remove("active-tool"));
        } else {
            popup.hide();
        }
    }
}