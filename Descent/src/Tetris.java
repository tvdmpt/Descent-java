import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class Tetris extends JFrame {

    public Tetris() {
        setTitle("Тетрис");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);

        // Экран выбора размера поля
        showMenuScreen();

        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void showMenuScreen() {
        getContentPane().removeAll();

        JPanel menu = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("ТЕТРИС", SwingConstants.CENTER);
        title.setFont(new Font("Monospaced", Font.BOLD, 32));
        c.gridx = 0; c.gridy = 0;
        menu.add(title, c);

        JLabel subtitle = new JLabel("Выберите размер поля:", SwingConstants.CENTER);
        subtitle.setFont(new Font("Monospaced", Font.PLAIN, 14));
        c.gridy = 1;
        menu.add(subtitle, c);

        String[] labels = {"Малое (8×16)", "Стандартное (10×20)", "Большое (14×26)"};
        int[]    cols   = {8,  10, 14};
        int[]    rows   = {16, 20, 26};

        for (int i = 0; i < 3; i++) {
            final int cols_i = cols[i];
            final int rows_i = rows[i];
            JButton btn = new JButton(labels[i]);
            btn.setFont(new Font("Monospaced", Font.PLAIN, 14));
            c.gridy = 2 + i;
            btn.addActionListener(e -> startGame(cols_i, rows_i));
            menu.add(btn, c);
        }

        getContentPane().add(menu);
        pack();
        setLocationRelativeTo(null);
        revalidate();
        repaint();
    }

    private void startGame(int cols, int rows) {
        getContentPane().removeAll();
        GamePanel game = new GamePanel(cols, rows, this);
        getContentPane().add(game);
        pack();
        setLocationRelativeTo(null);
        revalidate();
        repaint();
        game.requestFocusInWindow();
        game.start();
    }

    // Вызывается из GamePanel при game over или при нажатии «В меню»
    void returnToMenu() {
        showMenuScreen();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Tetris::new);
    }
}

// ─── Игровая панель ──────────────────────────────────────────────────────────

class GamePanel extends JPanel {

    // Размер одной клетки в пикселях
    private static final int CELL = 28;

    private final int COLS;
    private final int ROWS;
    private final Tetris frame;

    // Поле: 0 = пусто, 1 = занято
    private int[][] board;

    // Текущая фигура
    private int[][] curPiece;   // форма (матрица)
    private int curX, curY;     // позиция на поле

    private Timer timer;
    private boolean gameOver = false;
    private boolean paused   = false;
    private int score = 0;
    private int level = 1;
    private int linesCleared = 0;

    // Все тетромино (форма в виде матриц)
    private static final int[][][] PIECES = {
        // I
        {{1,1,1,1}},
        // O
        {{1,1},{1,1}},
        // T
        {{0,1,0},{1,1,1}},
        // S
        {{0,1,1},{1,1,0}},
        // Z
        {{1,1,0},{0,1,1}},
        // L
        {{1,0},{1,0},{1,1}},
        // J
        {{0,1},{0,1},{1,1}}
    };

    GamePanel(int cols, int rows, Tetris frame) {
        this.COLS  = cols;
        this.ROWS  = rows;
        this.frame = frame;

        setPreferredSize(new Dimension(COLS * CELL + 120, ROWS * CELL));
        setBackground(Color.WHITE);
        setFocusable(true);

        board = new int[ROWS][COLS];

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (gameOver) return;
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_LEFT:  tryMove(curPiece, curX - 1, curY); break;
                    case KeyEvent.VK_RIGHT: tryMove(curPiece, curX + 1, curY); break;
                    case KeyEvent.VK_DOWN:  tryMove(curPiece, curX, curY + 1); break;
                    case KeyEvent.VK_UP:    tryMove(rotate(curPiece), curX, curY); break;
                    case KeyEvent.VK_SPACE: hardDrop(); break;
                    case KeyEvent.VK_P:     togglePause(); break;
                }
            }
        });
    }

    void start() {
        spawnPiece();
        timer = new Timer(getDelay(), e -> tick());
        timer.start();
    }

    private int getDelay() {
        return Math.max(100, 500 - (level - 1) * 40);
    }

    private void tick() {
        if (paused) return;
        if (!tryMove(curPiece, curX, curY + 1)) {
            placePiece();
            score += 10 * level; // очки за каждую приземлённую фигуру
            clearLines();
            spawnPiece();
            repaint();
        }
    }

    private void spawnPiece() {
        int idx = (int)(Math.random() * PIECES.length);
        curPiece = PIECES[idx];
        curX = COLS / 2 - curPiece[0].length / 2;
        curY = 0;

        if (!isValid(curPiece, curX, curY)) {
            gameOver = true;
            timer.stop();
            repaint();
        }
    }

    private boolean tryMove(int[][] piece, int nx, int ny) {
        if (isValid(piece, nx, ny)) {
            curPiece = piece;
            curX = nx;
            curY = ny;
            repaint();
            return true;
        }
        return false;
    }

    private boolean isValid(int[][] piece, int x, int y) {
        for (int r = 0; r < piece.length; r++) {
            for (int c = 0; c < piece[r].length; c++) {
                if (piece[r][c] == 0) continue;
                int nx = x + c;
                int ny = y + r;
                if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) return false;
                if (board[ny][nx] != 0) return false;
            }
        }
        return true;
    }

    private void placePiece() {
        for (int r = 0; r < curPiece.length; r++)
            for (int c = 0; c < curPiece[r].length; c++)
                if (curPiece[r][c] != 0)
                    board[curY + r][curX + c] = 1;
    }

    private void clearLines() {
        int cleared = 0;
        for (int r = ROWS - 1; r >= 0; r--) {
            if (isLineFull(r)) {
                removeLine(r);
                r++; // проверяем ту же строку снова
                cleared++;
            }
        }
        if (cleared > 0) {
            linesCleared += cleared;
            score += cleared * cleared * 100 * level;
            level = linesCleared / 10 + 1;
            timer.setDelay(getDelay());
        }
    }

    private boolean isLineFull(int r) {
        for (int c = 0; c < COLS; c++)
            if (board[r][c] == 0) return false;
        return true;
    }

    private void removeLine(int row) {
        for (int r = row; r > 0; r--)
            board[r] = board[r - 1].clone();
        board[0] = new int[COLS];
    }

    private void hardDrop() {
        int dropped = 0;
        while (tryMove(curPiece, curX, curY + 1)) dropped++;
        score += dropped * 2; // бонус за быстрый сброс
        placePiece();
        score += 10 * level;
        clearLines();
        spawnPiece();
        repaint();
    }

    private int[][] rotate(int[][] piece) {
        int rows = piece.length, cols = piece[0].length;
        int[][] rotated = new int[cols][rows];
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                rotated[c][rows - 1 - r] = piece[r][c];
        return rotated;
    }

    private void togglePause() {
        paused = !paused;
        repaint();
    }

    // ─── Отрисовка ───────────────────────────────────────────────────────────

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Поле
        drawBoard(g);

        // Текущая фигура
        if (!gameOver) drawPiece(g);

        // Боковая панель
        drawSidePanel(g);

        // Оверлеи
        if (paused)   drawOverlay(g, "ПАУЗА");
        if (gameOver) drawGameOver(g);
    }

    private void drawBoard(Graphics g) {
        // Фон поля
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, COLS * CELL, ROWS * CELL);

        // Занятые клетки
        g.setColor(Color.BLACK);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (board[r][c] != 0)
                    g.fillRect(c * CELL + 1, r * CELL + 1, CELL - 2, CELL - 2);

        // Сетка
        g.setColor(new Color(220, 220, 220));
        for (int r = 0; r <= ROWS; r++) g.drawLine(0, r * CELL, COLS * CELL, r * CELL);
        for (int c = 0; c <= COLS; c++) g.drawLine(c * CELL, 0, c * CELL, ROWS * CELL);

        // Граница поля
        g.setColor(Color.BLACK);
        g.drawRect(0, 0, COLS * CELL, ROWS * CELL);
    }

    private void drawPiece(Graphics g) {
        g.setColor(Color.DARK_GRAY);
        for (int r = 0; r < curPiece.length; r++)
            for (int c = 0; c < curPiece[r].length; c++)
                if (curPiece[r][c] != 0)
                    g.fillRect((curX + c) * CELL + 1, (curY + r) * CELL + 1, CELL - 2, CELL - 2);
    }

    private void drawSidePanel(Graphics g) {
        int x = COLS * CELL + 10;
        g.setColor(Color.BLACK);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));

        g.drawString("Очки:", x, 30);
        g.drawString(String.valueOf(score), x, 48);

        g.drawString("Уровень:", x, 80);
        g.drawString(String.valueOf(level), x, 98);

        g.drawString("Линии:", x, 130);
        g.drawString(String.valueOf(linesCleared), x, 148);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.drawString("← → движение", x, 200);
        g.drawString("↑  поворот",   x, 218);
        g.drawString("↓  вниз",      x, 236);
        g.drawString("SP сброс",     x, 254);
        g.drawString("P  пауза",     x, 272);
    }

    private void drawOverlay(Graphics g, String text) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fillRect(0, 0, COLS * CELL, ROWS * CELL);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Monospaced", Font.BOLD, 24));
        FontMetrics fm = g.getFontMetrics();
        int tx = (COLS * CELL - fm.stringWidth(text)) / 2;
        int ty = ROWS * CELL / 2;
        g.drawString(text, tx, ty);
    }

    private void drawGameOver(Graphics g) {
        drawOverlay(g, "GAME OVER");

        // Кнопка «В меню» рисуется отдельно через Swing, добавим её один раз
        if (getComponentCount() == 0) {
            JButton menuBtn = new JButton("В меню");
            menuBtn.setFont(new Font("Monospaced", Font.BOLD, 14));
            menuBtn.setBounds(COLS * CELL / 2 - 50, ROWS * CELL / 2 + 20, 100, 30);
            menuBtn.addActionListener(e -> frame.returnToMenu());
            setLayout(null);
            add(menuBtn);
            revalidate();
        }
    }
}
