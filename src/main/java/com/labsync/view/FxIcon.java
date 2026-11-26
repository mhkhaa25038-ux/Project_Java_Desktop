package com.labsync.view;

import javafx.scene.shape.SVGPath;

/** Small, uniform outline icons (24 x 24 vector paths), no external icon fonts. */
public final class FxIcon {
  private FxIcon() {}
  public static SVGPath of(String name) {
    String path=switch(name) {
      case "home" -> "M3 10 L12 3 L21 10 V21 H3 Z M9 21 V13 H15 V21";
      case "calendar" -> "M4 5 H20 V21 H4 Z M4 10 H20 M8 2 V7 M16 2 V7";
      case "people" -> "M16 20 V18 C16 15 14 14 12 14 H7 C5 14 3 16 3 19 V20 M14 5 C17 5 17 11 14 11 M10 4 C13 4 13 11 10 11 C7 11 7 4 10 4 M17 14 C20 14 21 17 21 20";
      case "book" -> "M4 4 Q10 2 12 6 Q15 2 21 4 V20 Q15 18 12 21 Q9 18 4 20 Z M12 6 V21";
      case "monitor" -> "M3 4 H21 V17 H3 Z M8 21 H16 M12 17 V21";
      case "warning" -> "M12 3 L22 21 H2 Z M12 9 V14 M12 17 V18";
      case "wrench" -> "M21 5 C17 2 13 5 14 9 L6 17 L4 17 L3 20 L6 22 L9 21 L9 19 L17 11 C21 12 23 8 21 5 Z";
      case "user" -> "M12 12 C16 12 16 4 12 4 C8 4 8 12 12 12 Z M4 21 V19 C4 13 20 13 20 19 V21";
      case "chart" -> "M4 4 V21 H21 M8 17 V12 M13 17 V7 M18 17 V10";
      case "bell" -> "M18 8 C18 5 16 3 12 3 C8 3 6 5 6 8 V13 L3 17 H21 L18 13 Z M10 20 C11 22 13 22 14 20";
      case "logout" -> "M10 4 H5 V20 H10 M14 7 L19 12 L14 17 M19 12 H9";
      case "login" -> "M15 4 H20 V20 H15 M9 7 L14 12 L9 17 M14 12 H4";
      case "plus" -> "M12 4 V20 M4 12 H20";
      case "edit" -> "M4 20 H9 L20 9 L15 4 L4 15 Z M13 6 L18 11";
      case "x" -> "M5 5 L19 19 M19 5 L5 19";
      case "trash" -> "M4 7 H20 M9 7 V4 H15 V7 M6 7 L7 21 H17 L18 7 M10 10 V18 M14 10 V18";
      case "refresh" -> "M20 7 V3 M20 7 H16 M20 7 C17 2 8 2 5 8 M4 17 V21 M4 17 H8 M4 17 C7 22 16 22 19 16";
      case "eye" -> "M2 12 Q12 2 22 12 Q12 22 2 12 Z M12 9 C16 9 16 15 12 15 C8 15 8 9 12 9 Z";
      case "eye-off" -> "M2 12 Q12 2 22 12 Q12 22 2 12 Z M12 9 C16 9 16 15 12 15 C8 15 8 9 12 9 Z M3 3 L21 21";
      case "download" -> "M12 3 V16 M7 11 L12 16 L17 11 M4 18 V21 H20 V18";
      case "check" -> "M4 13 L9 18 L20 6";
      case "filter" -> "M3 5 H21 L14 12 V20 L10 22 V12 Z";
      case "search" -> "M11 3 C16 3 19 6 19 11 C19 16 16 19 11 19 C6 19 3 16 3 11 C3 6 6 3 11 3 Z M17 17 L22 22";
      case "cube" -> "M12 2 L21 7 V17 L12 22 L3 17 V7 Z M3 7 L12 12 L21 7 M12 12 V22";
      case "shield" -> "M12 2 L21 6 V12 C21 17 17 20 12 22 C7 20 3 17 3 12 V6 Z M8 12 L11 15 L16 9";
      default -> "M5 5 H19 V19 H5 Z";
    };
    SVGPath icon=new SVGPath();icon.setContent(path);
    icon.getStyleClass().add("vector-icon");
    icon.setScaleX(0.82);icon.setScaleY(0.82);
    return icon;
  }
}
