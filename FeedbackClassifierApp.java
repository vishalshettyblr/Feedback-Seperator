import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class FeedbackClassifierApp extends JFrame {

    // --- UI Components ---
    private JTextArea originalFeedbackArea;
    private JTextArea goodFeedbackArea;
    private JTextArea badFeedbackArea;
    private JTextArea neutralFeedbackArea;

    private JButton loadFileButton;
    private JButton processButton;
    private JLabel selectedFileLabel;
    private JLabel statusLabel;
    private JPanel mainPanel; // Made a field to access from processFeedback for JTabbedPane


    // --- Data ---
    private File selectedFile;
    private List<String> feedbackLines;

    // --- NLP Configuration ---
    private static final double SIMILARITY_THRESHOLD = 0.15; // Min similarity to consider a match
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "an", "and", "are", "as", "at", "be", "but", "by", "for", "if", "in", "into", "is", "it",
            "no", "not", "of", "on", "or", "such", "that", "the", "their", "then", "there", "these",
            "they", "this", "to", "was", "will", "with", "i", "me", "my", "myself", "we", "our", "ours",
            "ourselves", "you", "your", "yours", "he", "him", "his", "she", "her", "hers", "its", "they",
            "them", "what", "which", "who", "whom", "why", "how", "all", "any", "both", "each", "few",
            "more", "most", "other", "some", "so", "than", "too", "very", "can", "just", "should", "now"
    ));

    // --- "Manual Training" - Example Sentence Lists ---
    // YOU EDIT THESE LISTS MANUALLY IN THE CODE!
    // Add or remove full sentences, then recompile and run.
    private List<String> positiveTrainingSentences = new ArrayList<>(Arrays.asList(
            "This product is amazing and I absolutely love its features.",
            "The customer service was excellent and very helpful.",
            "I am very happy with my purchase, it exceeded my expectations.",
            "What a fantastic experience, I would highly recommend this to everyone.",
            "The quality is superb and it's great value for money.",
            "Fast delivery and the item was in perfect condition."
    ));

    private List<String> negativeTrainingSentences = new ArrayList<>(Arrays.asList(
            "The product broke after just one week, very poor quality.",
            "Customer support was terrible and unhelpful with my issue.",
            "I am extremely disappointed with this purchase, it was a waste of money.",
            "This is the worst service I have ever received.",
            "The item arrived damaged and the company is difficult to deal with.",
            "The customer service was terrible and very slow.",
            "Unfortunately, the software is full of bugs and very confusing to use."
    ));

    private List<String> neutralTrainingSentences = new ArrayList<>(Arrays.asList(
            "The product is okay, it does what it says on the tin.",
            "The delivery time was average for this type of item.",
            "It's an acceptable solution, nothing special but it works.",
            "The features are standard and meet basic requirements.",
            "My experience was neither good nor bad, just fine.",
            "This is a standard product with no outstanding features."
    ));


    public FeedbackClassifierApp() {
        super("Feedback Sentiment Classifier (Sentence-Based)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setPreferredSize(new Dimension(1050, 700)); // Adjusted size back

        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (Exception e) {
            System.err.println("Nimbus Look and Feel not found. Using default.");
        }

        initComponents();
        layoutComponents();
        attachListeners();

        pack();
        setLocationRelativeTo(null);
    }

    private void initComponents() {
        originalFeedbackArea = new JTextArea(15, 45);
        originalFeedbackArea.setEditable(false);
        originalFeedbackArea.setLineWrap(true);
        originalFeedbackArea.setWrapStyleWord(true);
        originalFeedbackArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));

        goodFeedbackArea = createStyledTextArea(new Color(220, 255, 220), new Color(0, 100, 0), 10);
        badFeedbackArea = createStyledTextArea(new Color(255, 220, 220), new Color(139, 0, 0), 10);
        neutralFeedbackArea = createStyledTextArea(new Color(225, 235, 250), new Color(60, 60, 90), 10);

        loadFileButton = new JButton("Load TXT File");
        styleButton(loadFileButton, new Color(0, 122, 204));

        processButton = new JButton("Process Feedback");
        styleButton(processButton, new Color(34, 139, 34));
        processButton.setEnabled(false);

        selectedFileLabel = new JLabel("No file selected.");
        selectedFileLabel.setFont(new Font("Segoe UI", Font.ITALIC, 13));
        selectedFileLabel.setForeground(Color.DARK_GRAY);

        statusLabel = new JLabel("Status: Ready");
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        statusLabel.setForeground(Color.GRAY);
    }

    private JTextArea createStyledTextArea(Color bgColor, Color fgColor, int rows) {
        JTextArea textArea = new JTextArea(rows, 30);
        textArea.setEditable(false);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setBackground(bgColor);
        textArea.setForeground(fgColor);
        textArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        textArea.setBorder(new EmptyBorder(8, 8, 8, 8));
        return textArea;
    }

    private void styleButton(JButton button, Color bgColor) {
        button.setBackground(bgColor);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
        button.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(bgColor.darker(), 1),
                new EmptyBorder(10, 18, 10, 18)
        ));
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                if (button.isEnabled()) button.setBackground(bgColor.brighter());
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                if (button.isEnabled()) button.setBackground(bgColor);
            }
        });
    }

    private void layoutComponents() {
        mainPanel = new JPanel(new BorderLayout(15, 15));
        mainPanel.setBorder(new EmptyBorder(20, 20, 20, 20));
        mainPanel.setBackground(new Color(240, 245, 250));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        topPanel.setOpaque(false);
        topPanel.add(loadFileButton);
        topPanel.add(selectedFileLabel);
        mainPanel.add(topPanel, BorderLayout.NORTH);

        JPanel inputPanel = new JPanel(new BorderLayout(8,8));
        inputPanel.setOpaque(false);
        inputPanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(170, 190, 210)),
                " Original Feedback Content ", TitledBorder.DEFAULT_JUSTIFICATION, TitledBorder.DEFAULT_POSITION,
                new Font("Segoe UI", Font.BOLD, 16), new Color(40,60,80)
        ));
        inputPanel.add(new JScrollPane(originalFeedbackArea), BorderLayout.CENTER);

        JTabbedPane outputTabbedPane = new JTabbedPane();
        outputTabbedPane.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
        outputTabbedPane.addTab("👍 Good Feedback", new JScrollPane(goodFeedbackArea));
        outputTabbedPane.setBackgroundAt(0, new Color(180, 255, 180));
        outputTabbedPane.addTab("👎 Bad Feedback", new JScrollPane(badFeedbackArea));
        outputTabbedPane.setBackgroundAt(1, new Color(255, 180, 180));
        outputTabbedPane.addTab("😐 Neutral Feedback", new JScrollPane(neutralFeedbackArea));
        outputTabbedPane.setBackgroundAt(2, new Color(190, 210, 240));
        UIManager.put("TabbedPane.selectedForeground", new Color(0,51,102));
        UIManager.put("TabbedPane.contentBorderInsets", new Insets(8,8,8,8));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, inputPanel, outputTabbedPane);
        splitPane.setDividerLocation(500);
        splitPane.setResizeWeight(0.45);
        splitPane.setOpaque(false);
        splitPane.setBorder(null);
        mainPanel.add(splitPane, BorderLayout.CENTER);

        JPanel bottomProcessingPanel = new JPanel(new BorderLayout(15, 8));
        bottomProcessingPanel.setOpaque(false);
        bottomProcessingPanel.add(processButton, BorderLayout.EAST);
        bottomProcessingPanel.add(statusLabel, BorderLayout.CENTER);

        mainPanel.add(bottomProcessingPanel, BorderLayout.SOUTH); // Add bottomProcessingPanel directly
        add(mainPanel);
    }

    private void attachListeners() {
        loadFileButton.addActionListener(e -> loadFile());
        processButton.addActionListener(e -> processFeedback());
    }

    private Set<String> tokenizeSentence(String sentence) {
        if (sentence == null || sentence.trim().isEmpty()) {
            return new HashSet<>();
        }
        String[] words = sentence.toLowerCase().split("\\W+");
        Set<String> tokens = new HashSet<>();
        for (String word : words) {
            if (!word.isEmpty() && !STOP_WORDS.contains(word)) {
                tokens.add(word);
            }
        }
        return tokens;
    }

    private double jaccardSimilarity(Set<String> set1, Set<String> set2) {
        if (set1.isEmpty() && set2.isEmpty()) return 1.0;
        if (set1.isEmpty() || set2.isEmpty()) return 0.0;

        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);

        Set<String> union = new HashSet<>(set1);
        union.addAll(set2);

        if (union.isEmpty()) return 1.0;

        return (double) intersection.size() / union.size();
    }

    private String classifySentiment(String text) {
        Set<String> inputWords = tokenizeSentence(text);
        if (inputWords.isEmpty()) return "NEUTRAL";

        double maxPositiveSimilarity = 0.0;
        for (String trainSentence : positiveTrainingSentences) {
            maxPositiveSimilarity = Math.max(maxPositiveSimilarity, jaccardSimilarity(inputWords, tokenizeSentence(trainSentence)));
        }

        double maxNegativeSimilarity = 0.0;
        for (String trainSentence : negativeTrainingSentences) {
            maxNegativeSimilarity = Math.max(maxNegativeSimilarity, jaccardSimilarity(inputWords, tokenizeSentence(trainSentence)));
        }

        double maxNeutralSimilarity = 0.0;
        for (String trainSentence : neutralTrainingSentences) {
            maxNeutralSimilarity = Math.max(maxNeutralSimilarity, jaccardSimilarity(inputWords, tokenizeSentence(trainSentence)));
        }

        if (maxPositiveSimilarity >= SIMILARITY_THRESHOLD &&
            maxPositiveSimilarity > maxNegativeSimilarity &&
            maxPositiveSimilarity > maxNeutralSimilarity) {
            return "GOOD";
        } else if (maxNegativeSimilarity >= SIMILARITY_THRESHOLD &&
                   maxNegativeSimilarity > maxPositiveSimilarity &&
                   maxNegativeSimilarity > maxNeutralSimilarity) {
            return "BAD";
        } else if (maxNeutralSimilarity >= SIMILARITY_THRESHOLD &&
                   maxNeutralSimilarity > maxPositiveSimilarity &&
                   maxNeutralSimilarity > maxNegativeSimilarity) {
             return "NEUTRAL";
        } else {
             if (Math.max(maxPositiveSimilarity, Math.max(maxNegativeSimilarity, maxNeutralSimilarity)) < SIMILARITY_THRESHOLD) {
                 return "NEUTRAL";
             }
            return "NEUTRAL";
        }
    }

    private void loadFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Feedback TXT File");
        fileChooser.setFileFilter(new FileNameExtensionFilter("Text Files (*.txt)", "txt"));
        fileChooser.setCurrentDirectory(new File(System.getProperty("user.home")));

        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            selectedFile = fileChooser.getSelectedFile();
            selectedFileLabel.setText("File: " + selectedFile.getName());
            selectedFileLabel.setForeground(new Color(0,100,0));
            statusLabel.setText("Status: File loaded. Ready to process.");
            statusLabel.setForeground(new Color(0,100,0));

            originalFeedbackArea.setText(""); goodFeedbackArea.setText("");
            badFeedbackArea.setText(""); neutralFeedbackArea.setText("");
            feedbackLines = null;

            new SwingWorker<List<String>, Void>() {
                @Override protected List<String> doInBackground() throws Exception { return readFileContent(selectedFile); }
                @Override protected void done() {
                    try {
                        feedbackLines = get();
                        originalFeedbackArea.setText(String.join("\n", feedbackLines));
                        originalFeedbackArea.setCaretPosition(0);
                        processButton.setEnabled(true); styleButton(processButton, new Color(34, 139, 34));
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(FeedbackClassifierApp.this, "Error reading file: " + ex.getMessage(), "File Read Error", JOptionPane.ERROR_MESSAGE);
                        selectedFileLabel.setText("Error loading file."); selectedFileLabel.setForeground(Color.RED);
                        statusLabel.setText("Status: Error loading file."); statusLabel.setForeground(Color.RED);
                        processButton.setEnabled(false); styleButton(processButton, Color.LIGHT_GRAY);
                    }
                }
            }.execute();
        }
    }

    private List<String> readFileContent(File file) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            return reader.lines().collect(Collectors.toList());
        }
    }

    private void processFeedback() {
        if (feedbackLines == null || feedbackLines.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No feedback loaded to process.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        goodFeedbackArea.setText(""); badFeedbackArea.setText(""); neutralFeedbackArea.setText("");
        statusLabel.setText("Status: Processing..."); statusLabel.setForeground(new Color(255,140,0));

        new SwingWorker<Void, String[]>() {
            int goodCount = 0, badCount = 0, neutralCount = 0;
            @Override protected Void doInBackground() throws Exception {
                for (String line : feedbackLines) {
                    if (line.trim().isEmpty()) continue;
                    String sentiment = classifySentiment(line);
                    publish(new String[]{sentiment, line});
                    try { Thread.sleep(2); } catch (InterruptedException ignored) {}
                }
                return null;
            }
            @Override protected void process(List<String[]> chunks) {
                for (String[] chunk : chunks) {
                    String sentiment = chunk[0], line = chunk[1];
                    switch (sentiment) {
                        case "GOOD": goodFeedbackArea.append(line + "\n\n"); goodCount++; break;
                        case "BAD": badFeedbackArea.append(line + "\n\n"); badCount++; break;
                        case "NEUTRAL": neutralFeedbackArea.append(line + "\n\n"); neutralCount++; break;
                    }
                }
            }
            @Override protected void done() {
                goodFeedbackArea.setCaretPosition(0); badFeedbackArea.setCaretPosition(0); neutralFeedbackArea.setCaretPosition(0);
                statusLabel.setText(String.format("Status: Processing complete. Good: %d, Bad: %d, Neutral: %d", goodCount, badCount, neutralCount));
                statusLabel.setForeground(new Color(0,128,0));

                 if (mainPanel != null && mainPanel.getComponentCount() > 1) {
                    Component centerComponent = mainPanel.getComponent(1);
                    if (centerComponent instanceof JSplitPane) {
                        JSplitPane split = (JSplitPane) centerComponent;
                        Component rightComponent = split.getRightComponent();
                        if (rightComponent instanceof JTabbedPane) {
                            JTabbedPane tabPane = (JTabbedPane) rightComponent;
                             if (tabPane.getTabCount() == 3) {
                                tabPane.setTitleAt(0, String.format("👍 Good (%d)", goodCount));
                                tabPane.setTitleAt(1, String.format("👎 Bad (%d)", badCount));
                                tabPane.setTitleAt(2, String.format("😐 Neutral (%d)", neutralCount));
                            }
                        }
                    }
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            FeedbackClassifierApp app = new FeedbackClassifierApp();
            app.setVisible(true);
        });
    }
}