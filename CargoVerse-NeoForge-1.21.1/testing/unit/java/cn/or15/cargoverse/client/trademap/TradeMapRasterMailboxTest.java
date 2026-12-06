package cn.or15.cargoverse.client.trademap;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TradeMapRasterMailboxTest {
    private static final class Image {
        final AtomicInteger releases = new AtomicInteger();
        void close() { assertEquals(1, releases.incrementAndGet(), "Image released twice"); }
    }

    @Test void resetReleasesQueuedImagesAndRejectsOldGenerations() {
        var mailbox = new TradeMapRasterMailbox<Image>(Image::close);
        var queued = new Image();
        long previous = mailbox.generation();
        mailbox.offer(previous, queued);
        mailbox.reset();
        var late = new Image();
        mailbox.offer(previous, late);
        mailbox.reset();
        assertEquals(1, queued.releases.get());
        assertEquals(1, late.releases.get());
        assertNull(mailbox.poll());
    }

    @Test void runningWorkerDisposesLateImageWithoutAnotherClientFrame() throws Exception {
        var mailbox = new TradeMapRasterMailbox<Image>(Image::close);
        long generation = mailbox.generation();
        var started = new CountDownLatch(1);
        var finish = new CountDownLatch(1);
        var image = new Image();
        var worker = new Thread(() -> {
            started.countDown();
            try {
                if (!finish.await(5, TimeUnit.SECONDS)) throw new AssertionError("Worker never released");
                mailbox.offer(generation, image);
            } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        });
        worker.start();
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            mailbox.reset();
        } finally {
            finish.countDown();
            worker.join(5000);
        }
        assertFalse(worker.isAlive());
        assertEquals(1, image.releases.get());
        assertNull(mailbox.poll());
    }

    @Test void polledImageBelongsToConsumerAndNewSessionRemainsUsable() {
        var mailbox = new TradeMapRasterMailbox<Image>(Image::close);
        var uploaded = new Image();
        mailbox.offer(mailbox.generation(), uploaded);
        assertSame(uploaded, mailbox.poll());
        mailbox.reset();
        assertEquals(0, uploaded.releases.get(), "Reset disposed a texture already owned by the client");
        uploaded.close();
        var next = new Image();
        mailbox.offer(mailbox.generation(), next);
        assertSame(next, mailbox.poll());
        next.close();
    }
}
