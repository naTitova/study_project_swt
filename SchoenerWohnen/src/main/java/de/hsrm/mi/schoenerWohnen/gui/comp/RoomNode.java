package de.hsrm.mi.schoenerWohnen.gui.comp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.Coordinate;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.Floor;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.FurnitureObject;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.Room;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.Validation.RuleViolation;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.Wall;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Model.WallObject;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Service.Commands.MoveRoomCommand;
import de.hsrm.mi.schoenerWohnen.anwendungslogik.Service.Commands.ResizeRoomCommand;
import de.hsrm.mi.schoenerWohnen.controller.MainController;
import javafx.scene.Cursor;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

// GUI fuer Room
//RoomNode kennt model Raum
// 
public class RoomNode extends Pane {

    private final Room room;
    private final MainController mainController;
    private final WallNode[] wn = new WallNode[4]; // N, E, S, W
    private final Circle[] handle = new Circle[4];
    private final Map<FurnitureObject, Coordinate> furnitureBackup = new HashMap<>();
    private final Map<WallObject, Double> wallObjectBackup = new HashMap<>();

    private double dragStartX, dragStartY;
    private double oldDragStartX, oldDragStartY;
    double dx, dy;
    private boolean dragging = false;
    private double oldLeft, oldTop, oldRight, oldBottom;

    public RoomNode(Room room, MainController mainController) {
        this.room = room;
        this.mainController = mainController; // Für Undo/Redo + Refresh
        setPickOnBounds(false); // Klick nur auf echte Fläche, nicht leere
        // einfacher vllcht ein romm ist 4 wande ?? why?Holt 4 Wände aus dem Modell und
        // erstellt WallNode
        List<Wall> walls = room.getWalls();
        for (int i = 0; i < 4; i++) {
            wn[i] = new WallNode(walls.get(i), mainController);
        }
        // Erzeugt 4 Resize-Handles (Ecken/Seiten für Größe ändern)
        for (int i = 0; i < 4; i++) {
            handle[i] = createHandle();
        }

        syncHandlePositions(); // Positionen der Handles richtig setzen
        setHandlesVisible(false); // Handles erstmal unsichtbar

        // Fügt Wände + Handles ins GUI
        getChildren().addAll(wn);
        getChildren().addAll(handle);

        setupResize(); // проще глагол Fügt Event-Listener fürs Resizing
        setupDragForWalls();// // Fügt Event-Listener fürs Verschieben
    }

    // zeichnen handle kliener roter punkt
    private Circle createHandle() {
        Circle c = new Circle(6, Color.RED);
        c.setStroke(Color.BLACK);
        c.setCursor(Cursor.HAND); // Hand-Mauszeiger
        c.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
        return c;
    }

    // zeigt oder versteckt alle Resize-Handles (rot Punkte)
    public void setHandlesVisible(boolean v) {
        for (Circle c : handle)
            c.setVisible(v);
    }

    // setzt die Positionen der Handles an die richtige Stelle der Wände
    private void syncHandlePositions() {
        handle[0].setCenterX(midX(wn[0]));
        handle[0].setCenterY(wn[0].getStartY());

        handle[2].setCenterX(midX(wn[2]));
        handle[2].setCenterY(wn[2].getStartY());

        handle[3].setCenterX(wn[3].getStartX());
        handle[3].setCenterY(midY(wn[3]));

        handle[1].setCenterX(wn[1].getStartX());
        handle[1].setCenterY(midY(wn[1]));
    }

    // berechnet die Mitte einer Wand (X-Richtung)
    private double midX(WallNode w) {
        return (w.getStartX() + w.getEndX()) * 0.5;
    }

    // berechnet die Mitte einer Wand (Y-Richtung)
    private double midY(WallNode w) {
        return (w.getStartY() + w.getEndY()) * 0.5;
    }

    // skalierung des Raums
    private void setupResize() {
        for (int i = 0; i < 4; i++) {
            final int index = i;
            // wenn Maus gedrückt → alte Koordinaten sichern
            handle[i].setOnMousePressed(e -> backupRoomCoordinates());

            // wenn Maus zieht → Wand-Seite bewegen (resize)
            handle[i].setOnMouseDragged(e -> {
                double x = e.getSceneX(), y = e.getSceneY();
                switch (index) {
                    case 0 -> room.resize(Double.NaN, y, null, null);
                    case 2 -> room.resize(Double.NaN, null, null, y);
                    case 3 -> room.resize(x, null, null, null);
                    case 1 -> room.resize(Double.NaN, null, x, null);
                }
                syncWallsAndHandles(); // Wände & Handles neu zeichnen
            });
            // Maus losgelassen → prüfen ob gültig
            handle[i].setOnMouseReleased(e -> {
                if (!isRoomValid()) { // falsch? zurücksetzen
                    restoreRoomCoordinates();
                    syncWallsAndHandles();
                } else {
                    mainController.execute( // korrekt? → Undo/Redo speichern
                            new ResizeRoomCommand(
                                    mainController.getProjectService(),
                                    room, oldLeft, oldTop, oldRight, oldBottom));
                    syncWallsAndHandles();
                    e.consume();
                }
                e.consume();
            });
        }
    }

    // verschiebt das Raum
    private void setupDragForWalls() {
        for (WallNode w : wn) {
            w.setOnMousePressed(e -> {
                dragStartX = e.getSceneX();
                dragStartY = e.getSceneY();
                backupRoomCoordinates();
                backupFurniturePositions();
                backupWallObjectOffsets();
                dragging = false;
                e.consume();

            });
            // Maus ziehen → verschiebt ganze Room + Möbel + Wandobjekte
            w.setOnMouseDragged(e -> {
                dragging = true;
                dx = e.getSceneX() - dragStartX;
                dy = e.getSceneY() - dragStartY;
                room.move(dx, dy); // Modell verschieben
                moveFurnitureInRoom(room, dx, dy); // Möbel mitziehen
                moveWallObjectsInRoom(room); // Türen/Fenster mitziehen
                syncWallsAndHandles(); // neu zeichnen
                dragStartX = e.getSceneX();
                dragStartY = e.getSceneY();
                e.consume();
            });
            // Maus los → prüfen ob gültig
            w.setOnMouseReleased(e -> {
                if (!dragging) {
                    e.consume();
                    return;
                }

                double totalDx = room.getLeft() - oldLeft;
                double totalDy = room.getTop() - oldTop;

                if (!isRoomValid()) { // falsch? alles zurück
                    restoreRoomCoordinates();
                    restoreFurniturePositions();
                    restoreWallObjectOffsets();
                    syncWallsAndHandles();

                } else {
                    mainController.execute(new MoveRoomCommand( // korrekt? → Undo/Redo speichern
                            mainController.getProjectService(),
                            room,
                            totalDx, totalDy));

                    syncWallsAndHandles();
                    e.consume();
                }

            });
        }
    }

    // Möbel in der Room verschieben (gleicher Offset dx,dy)
    private void moveFurnitureInRoom(Room room, double dx, double dy) {
        for (FurnitureObject f : room.getFurnitureObjects()) {
            Coordinate p = f.getPosition();
            f.setPosition(new Coordinate(p.getX() + (int) dx,
                    p.getY() + (int) dy));
            mainController.refreshNode(f);
        }
    }

    // Wandobjekte (Tür/Fenster) auch verschieben
    private void moveWallObjectsInRoom(Room room) {
        for (WallObject wo : room.getWallObjects()) {
            mainController.refreshNode(wo);
        }
    }

    // Speichert aktuelle Room-Koordinaten
    private void backupRoomCoordinates() {
        oldLeft = room.getLeft();
        oldTop = room.getTop();
        oldRight = room.getRight();
        oldBottom = room.getBottom();
    }

    // Setzt Room zurück auf alte Koordinaten
    private void restoreRoomCoordinates() {
        room.resize(oldLeft, oldTop, oldRight, oldBottom);
    }

    // Speichert Möbel-Positionen vor Verschieben
    private void backupFurniturePositions() {
        furnitureBackup.clear();
        for (FurnitureObject f : room.getFurnitureObjects()) {
            Coordinate pos = f.getPosition();
            furnitureBackup.put(f, new Coordinate(pos.getX(), pos.getY()));
        }
    }

    // Setzt Möbel zurück auf alte Positionen
    private void restoreFurniturePositions() {
        for (Map.Entry<FurnitureObject, Coordinate> entry : furnitureBackup.entrySet()) {
            entry.getKey().setPosition(entry.getValue());
            mainController.refreshNode(entry.getKey());
        }
    }

    // Speichert Offset von Türen/Fenstern нахуя
    private void backupWallObjectOffsets() {
        wallObjectBackup.clear();
        for (WallObject wo : room.getWallObjects()) {
            wallObjectBackup.put(wo, wo.getOffset());
        }
    }

    // нахуя Setzt Offset von Türen/Fenstern zurück
    private void restoreWallObjectOffsets() {
        for (Map.Entry<WallObject, Double> entry : wallObjectBackup.entrySet()) {
            entry.getKey().setOffset(entry.getValue());
            mainController.refreshNode(entry.getKey());
        }
    }

    // Prüft ob Room noch gültig ist (liegt im Floor, keine Fehler)
    private boolean isRoomValid() {
        Floor floor = mainController.getProjectService()
                .getCurrentProject()
                .getFloors()
                .stream()
                .filter(f -> f.getRooms().contains(room))
                .findFirst()
                .orElse(null);

        List<RuleViolation> violations = new ArrayList<>(mainController.validateRoom(room, floor));

        if (floor != null && !isInside(floor, room)) {
            violations.add(new RuleViolation("Raum liegt außerhalb der Etage", room));
        }

        if (!violations.isEmpty()) {
            mainController.showViolations(violations);
            return false;
        }
        return true;
    }

    // Prüft ob Room komplett innerhalb Floor ist
    public static boolean isInside(Floor floor, Room room) {
        return room.getLeft() >= floor.getX() &&
                room.getTop() >= floor.getY() &&
                room.getRight() <= floor.getX() + floor.getWidth() &&
                room.getBottom() <= floor.getY() + floor.getHeight();
    }

    // Aktualisiert Wände & Handles nach Modelländerung
    private void syncWallsAndHandles() {
        for (WallNode w : wn)
            w.syncWithModel();
        syncHandlePositions();

    }

    // Aktualisiert RoomNode nach Änderungen im Modell (z.B. Undo)
    public void refreshFromModel() {
        List<Wall> mw = room.getWalls();
        for (int i = 0; i < 4; i++) {
            if (wn[i].getWall() != mw.get(i)) {
                wn[i].setWall(mw.get(i));
            }
        }
        syncWallsAndHandles();
    }

    public WallNode[] getWallNodes() {
        return wn;
    }

    public Room getRoom() {
        return room;
    }

}
