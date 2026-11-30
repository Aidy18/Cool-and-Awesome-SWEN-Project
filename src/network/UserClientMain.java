package network;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

import io.grpc.StatusRuntimeException;
import network.UserCompute.ComputeResponse;

// Client main method
public class UserClientMain {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 50051;

    private UserClientMain() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("       GREATEST PRIME FACTOR COMPUTE ENGINE");
            System.out.println("       Version 1.0");

            List<String> numbers = getInputNumbers(scanner);

            if (numbers == null) {
                System.out.println("Input cancelled.");
                return;
            }

            Path outputPath = getOutputPath();

            if (outputPath == null) {
                System.out.println("Output cancelled.");
                return;
            }

            String delimiter = getDelimiter(scanner);

            System.out.println();
            System.out.println("Submitting computation request...");
            System.out.println("Number of integers to process: " + numbers.size());

            processRequest(numbers, outputPath, delimiter);

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            System.out.println();
            System.out.println("ERROR: " + exception.getMessage());
        } catch (StatusRuntimeException exception) {
            System.out.println();
            System.out.println("COMPUTATION FAILED");
            System.out.println("Unable to communicate with the compute server.");
            System.out.println(exception.getStatus().getDescription());
        } catch (IOException | IllegalArgumentException exception) {
            System.out.println();
            System.out.println("ERROR: " + exception.getMessage());
        }
    }

    private static void processRequest(List<String> numbers, Path outputPath, String delimiter)
            throws IOException, InterruptedException {
        try (GrpcClient client = new GrpcClient(SERVER_HOST, SERVER_PORT)) {
            ComputeResponse response = client.compute(numbers);

            if (!response.getIsSuccess()) {
                System.out.println();
                System.out.println("COMPUTATION FAILED");

                System.out.println(response.getMsg());
                return;
            }

            List<Integer> results = response.getResultsList();

            if (results.size() != numbers.size()) {
                System.out.println("COMPUTATION FAILED: Result count does not " + "match input count.");
                return;
            }

            writeResults(outputPath, results, delimiter);

            System.out.println();
            System.out.println("     COMPUTATION COMPLETE");
            System.out.println("Status: SUCCESS");
            System.out.println("Results saved to: " + outputPath);
            System.out.println("Numbers processed: " + results.size());

            displayResults(numbers, results);
        }
    }

    private static List<String> getInputNumbers(Scanner scanner) throws IOException {
        System.out.println();
        System.out.println("Select input method:");
        System.out.println("1. Upload an input file");
        System.out.println("2. Enter integers manually");
        System.out.print("Choice: ");

        String choice = scanner.nextLine().trim();

        if (choice.equals("1")) {
            Path inputPath = selectInputFile();

            if (inputPath == null) {
                return null;
            }

            if (!Files.isRegularFile(inputPath) || !Files.isReadable(inputPath)) {
                throw new IllegalArgumentException("Input file does not exist or cannot be read");
            }

            String contents = Files.readString(inputPath);

            return parseNumbers(contents);

        } else if (choice.equals("2")) {

            System.out.println("Enter integers separated by commas or spaces:");

            String input = scanner.nextLine();

            return parseNumbers(input);

        } else {
            throw new IllegalArgumentException("Invalid input selection");
        }
    }

    private static List<String> parseNumbers(String input) {

        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("No integers were provided");
        }

        String[] values = input.trim().split("[,\\s]+");

        List<String> numbers = new ArrayList<>();

        for (String value : values) {

            try {
                Integer.parseInt(value);
                numbers.add(value);

            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid integer: " + value);
            }
        }

        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("No integers were provided");
        }
        return numbers;
    }

    private static Path getOutputPath() {
        JFileChooser fileChooser = new JFileChooser();

        fileChooser.setDialogTitle("Choose Output Destination");

        // Default output filename, will get overwritten
        fileChooser.setSelectedFile(new java.io.File("results.txt"));

        int result = fileChooser.showSaveDialog(null);

        if (result == JFileChooser.APPROVE_OPTION) {
            return fileChooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        } else {
            return null;
        }
    }

    private static String getDelimiter(Scanner scanner) {
        System.out.println();
        System.out.println("Enter output delimiter.");
        System.out.println("Press Enter to use the default comma.");
        System.out.print("Delimiter: ");

        String delimiter = scanner.nextLine();

        if (delimiter.isEmpty()) {
            return ",";
        }

        return delimiter;
    }

    private static void writeResults(Path outputPath, List<Integer> results, String delimiter) throws IOException {
        Path parent = outputPath.getParent();

        if (parent != null && !Files.isDirectory(parent)) {
            throw new IllegalArgumentException("Output directory does not exist: " + parent);
        }

        String output = results.stream().map(String::valueOf).collect(Collectors.joining(delimiter));

        Files.writeString(outputPath, output + System.lineSeparator());
    }

    private static Path selectInputFile() {
        // Use file directory to allow user to choose
        JFileChooser fileChooser = new JFileChooser();

        fileChooser.setDialogTitle("Select Input File");

        // Restrict selection to text files, only
        FileNameExtensionFilter filter = new FileNameExtensionFilter("Text Files (*.txt)", "txt");
        fileChooser.setFileFilter(filter);

        int result = fileChooser.showOpenDialog(null);

        if (result == JFileChooser.APPROVE_OPTION) {
            return fileChooser.getSelectedFile().toPath();
        } else {
            return null;
        }
    }

    private static void displayResults(List<String> numbers, List<Integer> results) {
        System.out.println();
        System.out.println("Results:");

        for (int i = 0; i < numbers.size(); i++) {
            String parsedResult;
            if (results.get(i) < 0) {
                parsedResult = "none";
            } else {
                parsedResult = results.get(i).toString();
            }
            System.out.println(numbers.get(i) + " => " + (parsedResult));
        }
    }
}
