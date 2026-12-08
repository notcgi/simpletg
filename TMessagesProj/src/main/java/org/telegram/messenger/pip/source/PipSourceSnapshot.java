package org.telegram.messenger.pip.source;

import android.graphics.Canvas;
import android.graphics.Picture;
import android.graphics.RenderNode;
import android.os.Build;
import android.view.View;

import org.telegram.messenger.Utilities;

class PipSourceSnapshot {
    private final Picture picture;
    private final RenderNode node;

    public PipSourceSnapshot(int width, int height, Utilities.Callback<Canvas> onDraw) {
        picture = new Picture();
        onDraw.run(picture.beginRecording(width, height));
        picture.endRecording();

        
            node = new RenderNode("pip-node-" + View.generateViewId());
            node.setPosition(0, 0, width, height);
            node.beginRecording().drawPicture(picture);
            node.endRecording();
        
    }

    public void draw(Canvas canvas, float alpha) {
        
            if (node != null) {
                node.setAlpha(alpha);
                canvas.drawRenderNode(node);
            }
        
    }

    public void release() {
        
            node.discardDisplayList();
        
    }
}
