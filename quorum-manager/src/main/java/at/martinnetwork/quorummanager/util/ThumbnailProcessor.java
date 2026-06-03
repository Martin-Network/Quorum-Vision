package at.martinnetwork.quorummanager.util;

import at.martinnetwork.quorummanager.exceptions.InternalServerException;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.IntPointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Size;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

import static org.bytedeco.opencv.global.opencv_core.CV_8UC1;
import static org.bytedeco.opencv.global.opencv_imgcodecs.*;
import static org.bytedeco.opencv.global.opencv_imgproc.INTER_AREA;
import static org.bytedeco.opencv.global.opencv_imgproc.resize;

@Component
public class ThumbnailProcessor {

    private static final int TARGET_SIZE = 100;
    private static final float QUALITY_FACTOR = 0.65f;

    public InputStream createThumbnail(InputStream originalImageStream) {
        try {
            Mat processedImage = resizeImage(originalImageStream);
            return encodeToWebP(processedImage);
        } catch (Exception e) {
            throw new InternalServerException("Error during thumbnail generation", e);
        }
    }

    private Mat resizeImage(@NotNull InputStream inputStream) throws IOException {
        byte[] data = inputStream.readAllBytes();
        if (data.length == 0) {
            throw new InternalServerException("Cannot process empty image stream");
        }

        try (BytePointer pointer = new BytePointer(data)) {
            Mat buffer = new Mat(1, (int) pointer.limit(), CV_8UC1, pointer);
            Mat original = imdecode(buffer, IMREAD_UNCHANGED);

            if (original == null || original.empty()) {
                throw new InternalServerException("Failed to decode image data");
            }

            Mat resized = new Mat();
            resize(original, resized, new Size(TARGET_SIZE, TARGET_SIZE), 0, 0, INTER_AREA);

            // Cleanup
            buffer.deallocate();
            original.deallocate();

            return resized;
        }
    }

    private InputStream encodeToWebP(Mat image) {
        try (BytePointer outputBuffer = new BytePointer();
                IntPointer params = new IntPointer(2)) {

            params.put(0, IMWRITE_WEBP_QUALITY);
            params.put(1, (int) (QUALITY_FACTOR * 100));

            imencode(".webp", image, outputBuffer, params);

            byte[] result = new byte[(int) outputBuffer.limit()];
            outputBuffer.get(result);

            image.deallocate();

            return new ByteArrayInputStream(result);
        }
    }
}
