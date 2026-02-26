public class OperationAnalyzerTask implements Runnable {
    private final String op;
    public int resultsCount = 0;
    public int addedCount   = 0;
    public OperationAnalyzerTask(String op) {
        this.op = op;
    }
    @Override
    public void run() {
        System.out.println(">>> Thread 2 (OperationAnalyzer) STARTED");
        try {
            if (op.matches("\\d{13}")) {
                resultsCount = LibraryBookTracker.searchByISBN(op);
            } else if (op.split(":").length == 4) {
                addedCount = LibraryBookTracker.addBook(op);
            } else {
                resultsCount = LibraryBookTracker.searchByTitle(op);
            }
        } catch (Exception e) {
            LibraryBookTracker.errorCount++;
            LibraryBookTracker.logError(op, e);
            System.err.println("OperationAnalyzer error: " + e.getMessage());
        }
        System.out.println(">>> Thread 2 (OperationAnalyzer) FINISHED");
    }
}
