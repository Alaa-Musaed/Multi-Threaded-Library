public class FileReaderTask implements Runnable {
    public int validRecords = 0;
    @Override
    public void run() {
        System.out.println(">>> Thread 1 (FileReader) STARTED");
        try {
            validRecords = LibraryBookTracker.readCatalog();
        } catch (Exception e) {
            LibraryBookTracker.errorCount++;
            LibraryBookTracker.logError("<FileReader>", e);
            System.err.println("FileReader error: " + e.getMessage());
        }
        System.out.println(">>> Thread 1 (FileReader) FINISHED");
    }
}
