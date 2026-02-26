import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.*;

public class LibraryBookTracker {

    static final String HDR_FMT   = "%-30s %-20s %-15s %5s%n";
    static final String ROW_FMT   = "%-30s %-20s %-15s %5d%n";
    static final String SEPARATOR = "-".repeat(73);

    static File       catalogFile;
    static File       logFile;
    static List<Book> books      = new ArrayList<>();
    static int        errorCount = 0;

    public static void main(String[] args) {
        try {
            run(args);
        } catch (InsufficientArgumentsException | InvalidFileNameException e) {
            System.err.println("Error: " + e.getMessage());
            logError("<startup>", e);
        } catch (DuplicateISBNException e) {
            System.err.println("Error: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
        } finally {
            System.out.println("Thank you for using the Library Book Tracker.");
        }
    }

    static void run(String[] args) throws Exception {

        if (args.length < 2)
            throw new InsufficientArgumentsException(
                "Usage: java LibraryBookTracker <catalogFile.txt> <operationArgument>");

        String filePath = args[0];
        if (!filePath.toLowerCase().endsWith(".txt"))
            throw new InvalidFileNameException(
                "Catalog file must end with .txt, got: " + filePath);

        catalogFile = new File(filePath);

        File parentDir = catalogFile.getParentFile();
        if (parentDir == null) parentDir = new File(".");

        logFile = new File(parentDir, "errors.log");

        if (!parentDir.exists())
            parentDir.mkdirs();
        if (!catalogFile.exists())
            catalogFile.createNewFile();

        // Thread 1: FileReader - reads catalog file (args[0])
        FileReaderTask fileTask = new FileReaderTask();
        Thread fileThread = new Thread(fileTask, "FileReader");
        fileThread.start();
        System.out.println("Main: waiting for Thread 1 to finish (join)...");
        fileThread.join(); // WAIT - Thread 1 finishes completely

        // Thread 2: OperationAnalyzer - processes operation (args[1])
        OperationAnalyzerTask opTask = new OperationAnalyzerTask(args[1]);
        Thread opThread = new Thread(opTask, "OperationAnalyzer");
        opThread.start();
        System.out.println("Main: waiting for Thread 2 to finish (join)...");
        opThread.join(); // WAIT - Thread 2 finishes

        System.out.println();
        System.out.println("=== Statistics ===");
        System.out.printf("Valid records processed : %d%n", fileTask.validRecords);
        System.out.printf("Search results          : %d%n", opTask.resultsCount);
        System.out.printf("Books added             : %d%n", opTask.addedCount);
        System.out.printf("Errors encountered      : %d%n", errorCount);
    }

    static int readCatalog() throws IOException {
        int valid = 0;
        List<String> lines = Files.readAllLines(catalogFile.toPath());
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            try {
                books.add(Book.parse(line));
                valid++;
            } catch (BookCatalogException e) {
                errorCount++;
                logError(line, e);
            }
        }
        return valid;
    }

    static int searchByTitle(String keyword) {
        System.out.println("\n=== Title Search: \"" + keyword + "\" ===");
        printHeader();
        List<Book> results = books.stream()
            .filter(b -> b.title != null && b.title.toLowerCase().contains(keyword.toLowerCase()))
            .collect(Collectors.toList());
        if (results.isEmpty()) {
            System.out.println("No results found.");
        } else {
            results.forEach(LibraryBookTracker::printBook);
        }
        return results.size();
    }

    static int searchByISBN(String isbn) throws DuplicateISBNException {
        System.out.println("\n=== ISBN Search: " + isbn + " ===");
        List<Book> results = books.stream()
            .filter(b -> b.isbn.equals(isbn))
            .collect(Collectors.toList());
        if (results.size() > 1) {
            DuplicateISBNException ex = new DuplicateISBNException(
                "Multiple books found with ISBN " + isbn);
            logError(isbn, ex);
            errorCount++;
            throw ex;
        }
        printHeader();
        if (results.isEmpty()) {
            System.out.println("No results found.");
            return 0;
        }
        printBook(results.get(0));
        return 1;
    }

    static int addBook(String record) throws IOException {
        try {
            Book newBook = Book.parse(record);
            boolean dup = books.stream().anyMatch(b -> b.isbn.equals(newBook.isbn));
            if (dup) {
                DuplicateISBNException ex = new DuplicateISBNException(
                    "ISBN " + newBook.isbn + " already exists in catalog");
                logError(record, ex);
                errorCount++;
                System.err.println("Error: " + ex.getMessage());
                return 0;
            }
            books.add(newBook);
            books.sort(Comparator.comparing(b -> b.title.toLowerCase()));
            saveBooks();
            System.out.println("\n=== Book Added ===");
            printHeader();
            printBook(newBook);
            return 1;
        } catch (BookCatalogException e) {
            errorCount++;
            logError(record, e);
            System.err.println("Error: " + e.getMessage());
            return 0;
        }
    }

    static void printHeader() {
        System.out.printf(HDR_FMT, "Title", "Author", "ISBN", "Copies");
        System.out.println(SEPARATOR);
    }

    static void printBook(Book b) {
        System.out.printf(ROW_FMT, b.title, b.author, b.isbn, b.copies);
    }

    static void saveBooks() throws IOException {
        List<String> lines = books.stream()
            .map(Book::toLine)
            .collect(Collectors.toList());
        Files.write(catalogFile.toPath(), lines);
    }

    static void logError(String offendingText, Exception e) {
        try {
            File target = (logFile != null) ? logFile : new File(".", "errors.log");
            String entry = String.format(
                "[%s] INVALID: \"%s\" - %s: %s%n",
                LocalDateTime.now(),
                offendingText,
                e.getClass().getSimpleName(),
                e.getMessage()
            );
            Files.write(
                target.toPath(),
                entry.getBytes(),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
            );
        } catch (IOException ioe) {
            System.err.println("Failed to write to errors.log: " + ioe.getMessage());
        }
    }
}
