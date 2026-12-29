/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package tf.gpx.edit.extension;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.paint.Color;

/**
 * Known color values in garmin mapsource & basecamp
 * @author thomas
 */
public enum GarminColor {
    Black(Color.BLACK),
    DarkRed(Color.DARKRED),
    DarkGreen(Color.DARKGREEN),
    DarkYellow(Color.GOLDENROD),
    DarkBlue(Color.DARKBLUE),
    DarkMagenta(Color.DARKMAGENTA),
    DarkCyan(Color.DARKCYAN),
    LightGray(Color.LIGHTGRAY),
    DarkGray(Color.DARKGRAY),
    Red(Color.RED),
    Green(Color.GREEN),
    Yellow(Color.YELLOW),
    Blue(Color.BLUE),
    Magenta(Color.MAGENTA),
    Cyan(Color.CYAN),
    White(Color.WHITE),
    Transparent(Color.TRANSPARENT);

    private final Color myJavaFXColor;

    private GarminColor(final Color javaFXcolor) {
        myJavaFXColor = javaFXcolor;
    }

    public Color getJavaFXColor() {
        return myJavaFXColor;
    }

    public static boolean isGarminDisplayColor(final String name) {
        boolean result = false;

        for (GarminColor color : GarminColor.values()) {
            if (color.name().equals(name)) {
                result = true;
                break;
            }
        }

        return result;
    }

    /**
     * @param col any color
     * @return the garmin color - the nearest one if garmin doesn't know this color
     */
    public static GarminColor getGarminColorForJavaFXColor(final Color col) {
        for (GarminColor color : GarminColor.values()) {
            if (color.getJavaFXColor().equals(col)) {
                return color;
            }
        }

        return getGarminColorForRGB(col.getRed(), col.getGreen(), col.getBlue());
    }
    
    // get closest GarminColor for hex string
    // see https://stackoverflow.com/a/20670056 on how to do it
    public static GarminColor getGarminColorForHexColor(final String color) {
        String inColor = color;
        if (inColor == null) {
            throw new IllegalArgumentException("Argument is null");
        }
        if (inColor.startsWith("#")) {
            inColor = inColor.substring(1);
        }
        if (inColor.length() < 6) {
            throw new IllegalArgumentException("Argument is to short: " + inColor);
        }
        
        int hexColor = Integer.decode("#" + inColor);
        double r = ((hexColor & 0xFF0000) >> 16) / 255.0;
        double g = ((hexColor & 0xFF00) >> 8) / 255.0;
        double b = (hexColor & 0xFF) / 255.0;

        return getGarminColorForRGB(r, g, b);
    }
    
    private static GarminColor getGarminColorForRGB(final double r, final double g, final double b) {
        GarminColor closestMatch = GarminColor.Black;
        double minMSE = Double.MAX_VALUE;
        double mse;

//        System.out.println("Searching for: " + r + ", " + g + ", " + b);
        for (GarminColor color : GarminColor.values()) {
            mse = computeMSE(color, r, g, b);
//            System.out.println("Distance: " + mse + " - " + color.getJavaFXColor().getRed() + ", " + color.getJavaFXColor().getGreen()+ ", " + color.getJavaFXColor().getBlue()+ " - " + color);
            if (mse < minMSE) {
                minMSE = mse;
                closestMatch = color;
                
//                System.out.println("Closest found!");
                // shortcut - it doesn't get better than this
                if (minMSE < 0.0001) {
                    break;
                }
            }
        }
        
        return closestMatch;
    }
    
    private static double computeMSE(final GarminColor color, final double r, final double g, final double b) {
        return ((color.getJavaFXColor().getRed()-r)*(color.getJavaFXColor().getRed()-r) + 
               (color.getJavaFXColor().getGreen()-g)*(color.getJavaFXColor().getGreen()-g) + 
               (color.getJavaFXColor().getBlue()-b)*(color.getJavaFXColor().getBlue()-b)) / 3.0;
    }
    
    public static List<Color> getGarminColorsAsJavaFXColors() {
        List<Color> result = new ArrayList<>();
        
        for (GarminColor color : GarminColor.values()) {
            result.add(color.getJavaFXColor());
        }
        
        return result;
    }
}
