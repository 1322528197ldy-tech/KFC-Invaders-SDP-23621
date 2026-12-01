package entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import screen.Screen;
import engine.Cooldown;
import engine.Core;
import engine.DrawManager;
import engine.DrawManager.SpriteType;
import engine.GameSettings;
import engine.GameSettings.MovementPattern;
import engine.GameSettings.FiringPattern;

/**
 * Groups enemy ships into a formation that moves together.
 * 
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 * 
 */
public class EnemyShipFormation implements Iterable<EnemyShip> {

	/** Initial position in the x-axis. */
	private static final int INIT_POS_X = 20;
	/** Initial position in the y-axis. */
	private static final int INIT_POS_Y = 100;
	/** Distance between ships. */
	private static final int SEPARATION_DISTANCE = 40;
	/** Proportion of C-type ships. */
	private static final double PROPORTION_C = 0.2;
	/** Proportion of B-type ships. */
	private static final double PROPORTION_B = 0.4;
	/** Lateral speed of the formation. */
	private static final int X_SPEED = 8;
	/** Downwards speed of the formation. */
	private static final int Y_SPEED = 4;
	/** Speed of the bullets shot by the members. */
	private static final int BULLET_SPEED = 4;
	/** Proportion of differences between shooting times. */
	private static final double SHOOTING_VARIANCE = .2;
	/** Margin on the sides of the screen. */
	private static final int SIDE_MARGIN = 20;
	/** Margin on the bottom of the screen. */
	private static final int BOTTOM_MARGIN = 80;
	/** Distance to go down each pass. */
	private static final int DESCENT_DISTANCE = 20;
	/** Minimum speed allowed. */
	private static final int MINIMUM_SPEED = 10;
	/** Vertical range of the diagonal zig-zag, in pixels (Team A1). */
	private static final int DIAGONAL_RANGE = 40;
	/** How far the diagonal formation sinks each time it touches a side. */
	private static final int DIAGONAL_DESCENT = 12;
	private static final int DIAGONAL_PATROL_DISTANCE = 120;
	private static final int DIAGONAL_PATROL_INTERVAL = 10;
	/** Twelve-second loops at the campaign's 60 updates per second. */
	private static final int PATROL_CYCLE_FRAMES = 720;
	private static final int PATROL_WIDTH = 160;
	private static final int PATROL_HEIGHT = 120;
	private static final int PATROL_TOP_MARGIN = 40;
	/** Relative waypoints; the final point closes each route. */
	private static final double[][] DIAMOND_PATH = {
		{0, 0}, {0.5, -0.5}, {1, 0}, {0.5, 0.5}, {0, 0}
	};
	private static final double[][] RECTANGLE_PATH = {
		{0, 0}, {1, 0}, {1, 1}, {0, 1}, {0, 0}
	};
	private static final double[][] SIX_POINT_PATH = {
		{0, 0}, {0.5, 0.25}, {1, 0}, {1, 1}, {0.5, 0.75}, {0, 1}, {0, 0}
	};
	private static final MovementPattern[] MIXED_PATROL_PATTERNS = {
		MovementPattern.DIAMOND_PATROL, MovementPattern.SERPENTINE_PATROL,
		MovementPattern.FIGURE_EIGHT_PATROL
	};

	/** DrawManager instance. */
	private DrawManager drawManager;
	/** Application logger. */
	private Logger logger;
	/** Screen to draw ships on. */
	private Screen screen;

	/** List of enemy ships forming the formation. */
	private List<List<EnemyShip>> enemyShips;
	/** Minimum time between shots. */
	private Cooldown shootingCooldown;
	/** Number of ships in the formation - horizontally. */
	private int nShipsWide;
	/** Number of ships in the formation - vertically. */
	private int nShipsHigh;
	/** Time between shots. */
	private int shootingInterval;
	/** Variance in the time between shots. */
	private int shootingVariance;
	/** Initial ship speed. */
	private int baseSpeed;
	/** Speed of the ships. */
	private int movementSpeed;
	/** Current direction the formation is moving on. */
	private Direction currentDirection;
	/** Direction the formation was moving previously. */
	private Direction previousDirection;
	/** Interval between movements, in frames. */
	private int movementInterval;
	/** Total width of the formation. */
	private int width;
	/** Total height of the formation. */
	private int height;
	/** Position in the x-axis of the upper left corner of the formation. */
	private int positionX;
	/** Position in the y-axis of the upper left corner of the formation. */
	private int positionY;
	/** Width of one ship. */
	private int shipWidth;
	/** Height of one ship. */
	private int shipHeight;
	/** List of ships that are able to shoot. */
	private List<EnemyShip> shooters;
	/** Number of not destroyed ships. */
	private int shipCount;
	private final MovementPattern movementPattern;
	private final FiringPattern firingPattern;
	/** Original columns survive cleanup so destroying a wing never relabels the other wing. */
	private final Map<EnemyShip, Integer> originalColumns = new IdentityHashMap<>();
	private int firingStep;
	private final int spawnWidth;
	private final int spawnHeight;
	private final boolean partialSpawn;

    /** Opt-in centered arena for independent campaign entries; legacy formation starts stay unchanged. */
    private boolean centeredPatrol;
    private static final int CENTERED_TOP_MARGIN = 80;
    private static final int CENTERED_PATROL_RAISE = 36;
    private int centeredTop, centeredBottom;
    private int centeredLift;
    private int centeredOffsetX, centeredOffsetY;
    private int centeredAge;

    public final void centerForEntry() {
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE;
        int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
        for (EnemyShip enemy : this) {
            left = Math.min(left, enemy.getPositionX());
            right = Math.max(right, enemy.getPositionX() + enemy.getWidth());
            top = Math.min(top, enemy.getPositionY());
            bottom = Math.max(bottom, enemy.getPositionY() + enemy.getHeight());
        }
        if (left == Integer.MAX_VALUE) return;
        int dx = (this.screen.getWidth() - right - left) / 2;
        int dy = (this.screen.getHeight() - bottom - top) / 2;
        int headroom = Math.max(0, top + dy - CENTERED_TOP_MARGIN);
        boolean upwardRoute = isBipolarPatrol(this.movementPattern) || this.movementPattern == MovementPattern.MIXED_PATROL;
        this.centeredLift = Math.min(CENTERED_PATROL_RAISE, upwardRoute ? headroom / 2 : headroom);
        dy -= this.centeredLift;
        for (EnemyShip enemy : this) enemy.move(dx, dy);
        this.positionX += dx;
        this.positionY += dy;
        this.centeredTop = top + dy;
        this.centeredBottom = bottom + dy;
        this.centeredPatrol = true;
    }

    private static boolean isBipolarPatrol(MovementPattern pattern) {
        return pattern == MovementPattern.ELLIPSE_PATROL || pattern == MovementPattern.FIGURE_EIGHT_PATROL
                || pattern == MovementPattern.DIAMOND_PATROL;
    }

    private PatrolPoint centeredPoint(MovementPattern pattern, double phase) {
        if (pattern == MovementPattern.DIAGONAL_PATROL) {
            double diagonal = .5 * (1 - Math.cos(phase * Math.PI * 2));
            return new PatrolPoint(diagonal, diagonal);
        } else if (pattern == MovementPattern.RECTANGLE_PATROL || pattern == MovementPattern.CLASSIC || pattern == MovementPattern.DIAGONAL) {
            double progress = phase * 4;
            int leg = (int) progress;
            double fraction = progress - leg;
            double[] start = RECTANGLE_PATH[leg], end = RECTANGLE_PATH[leg + 1];
            return new PatrolPoint(start[0] + (end[0] - start[0]) * fraction, start[1] + (end[1] - start[1]) * fraction);
        } else return patrolPoint(pattern, phase);
    }

    private void advanceCenteredPatrol() {
        int cycle = switch (this.movementPattern) {
            case DIAGONAL_PATROL, FIGURE_EIGHT_PATROL -> 600;
            case SERPENTINE_PATROL -> 1080;
            case SIX_POINT_PATROL -> 540;
            case MIXED_PATROL -> 480;
            default -> PATROL_CYCLE_FRAMES;
        };
        int nextFrame = (this.patrolFrame + 1) % (cycle * (this.movementPattern == MovementPattern.MIXED_PATROL ? 3 : 1));
        MovementPattern pattern = this.movementPattern == MovementPattern.MIXED_PATROL
                ? MIXED_PATROL_PATTERNS[nextFrame / cycle] : this.movementPattern;
        double phase = (double) (nextFrame % cycle) / cycle;
        PatrolPoint point = centeredPoint(pattern, phase);
        // Recover the previous lower endpoint, then expand upward from the raised landing.
        int down = Math.max(0, this.screen.getHeight() - BOTTOM_MARGIN - this.centeredBottom - this.centeredLift);
        boolean bipolar = isBipolarPatrol(pattern);
        int previousUp = Math.max(0, this.centeredTop + this.centeredLift - CENTERED_TOP_MARGIN);
        int travelY = bipolar ? Math.min(PATROL_HEIGHT, 2 * Math.min(previousUp, down)) : Math.min(PATROL_HEIGHT, down);
        double vertical = bipolar
                ? 2 * point.y() * (point.y() < 0 ? Math.min(travelY / 2.0, this.centeredTop - CENTERED_TOP_MARGIN)
                                               : travelY / 2.0 + this.centeredLift)
                : point.y() * (travelY + this.centeredLift);
        double ramp = Math.min(1, ++this.centeredAge / 60.0);
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE;
        for (EnemyShip enemy : this)
            if (!enemy.isDestroyed()) {
                left = Math.min(left, enemy.getPositionX() - this.centeredOffsetX);
                right = Math.max(right, enemy.getPositionX() + enemy.getWidth() - this.centeredOffsetX);
            }
        int leftLimit = SIDE_MARGIN - left, rightLimit = this.screen.getWidth() - SIDE_MARGIN - right;
        int x = (int) Math.round((leftLimit + (rightLimit - leftLimit) * point.x()) * ramp);
        int y = (int) Math.round(vertical * ramp);
        // A centered arrival starts the route smoothly instead of teleporting back to its left endpoint.
        int stepX = Math.max(-4, Math.min(4, x - this.centeredOffsetX));
        MovementPattern previousPattern = this.movementPattern == MovementPattern.MIXED_PATROL
                ? MIXED_PATROL_PATTERNS[this.patrolFrame / cycle] : this.movementPattern;
        double direction = point.x() - centeredPoint(previousPattern, (double) (this.patrolFrame % cycle) / cycle).x();
        if (ramp >= 1) stepX = direction > 0 ? Math.max(0, stepX) : direction < 0 ? Math.min(0, stepX) : 0;
        int nextX = this.centeredOffsetX + stepX;
        if (ramp >= 1 && direction != 0 && (point.x() == 0 || point.x() == 1) && nextX != x) {
            moveFormation(stepX, 0);
            this.centeredOffsetX = nextX;
            return;
        }
        int nextY = this.centeredOffsetY + Math.max(-4, Math.min(4, y - this.centeredOffsetY));
        moveFormation(nextX - this.centeredOffsetX, nextY - this.centeredOffsetY);
        this.centeredOffsetX = nextX;
        this.centeredOffsetY = nextY;
        this.patrolFrame = nextFrame;
    }

	/** Diagonal travel from the spawn position, independent of which ships remain. */
	private int diagonalPatrolOffset;
	private int diagonalPatrolStep = Y_SPEED;
	/** Loop progress and applied offsets stay independent of surviving rows/columns. */
	private int patrolFrame;
	private int patrolOffsetX;
	private int patrolOffsetY;
	private int wallPatrolLeg;
	private int wallPatrolRemaining;
	private int wallPatrolTargetX;
	private double wallPatrolX;
	private double wallPatrolY;
	/** Horizontal step of the diagonal movement: positive is right. */
	private int diagonalStepX;
	/** Vertical step of the diagonal zig-zag: positive is down. */
	private int diagonalStepY;
	/** How far down the zig-zag currently is, from 0 to DIAGONAL_RANGE. */
	private int diagonalOffset;
	/** Pixels the formation still has to sink after touching a side. */
	private int pendingDescent;

	/** Directions the formation can move. */
	private enum Direction {
		/** Movement to the right side of the screen. */
		RIGHT,
		/** Movement to the left side of the screen. */
		LEFT,
		/** Movement to the bottom of the screen. */
		DOWN
	};

	/** Stable whole-level slot, including its machine type and health before batching. */
	public record SpawnSlot(int column, int row, SpriteType spriteType, int health) {
		public SpawnSlot {
			java.util.Objects.requireNonNull(spriteType);
			if (health < 1) throw new IllegalArgumentException("Enemy health must be positive");
		}
	}

	/** Create once per level, then partition this immutable plan into batches. */
	public static List<SpawnSlot> createSpawnPlan(GameSettings settings) {
		List<Integer> occupied = new ArrayList<>();
		int columns = settings.getFormationWidth();
		int rows = settings.getFormationHeight();
		for (int row = 0; row < rows; row++)
			for (int column = 0; column < columns; column++)
				if (settings.getFormationLayout().occupies(column, row, columns, rows))
					occupied.add(row * columns + column);
		Collections.shuffle(occupied);
		Set<Integer> elites = new HashSet<>(occupied.subList(0, settings.getTwoHitEnemyCount()));
		Collections.sort(occupied);
		List<SpawnSlot> plan = new ArrayList<>();
		for (int position : occupied) {
			int row = position / columns;
			SpriteType sprite = row / (float) rows < PROPORTION_C ? SpriteType.EnemyShipC1
					: row / (float) rows < PROPORTION_B + PROPORTION_C ? SpriteType.EnemyShipB1 : SpriteType.EnemyShipA1;
			plan.add(new SpawnSlot(position % columns, row, sprite, elites.contains(position) ? 2 : 1));
		}
		return List.copyOf(plan);
	}

	/**
	 * Constructor, sets the initial conditions.
	 * 
	 * @param gameSettings
	 *            Current game settings.
	 */
	public EnemyShipFormation(final GameSettings gameSettings) {
		this(gameSettings, createSpawnPlan(gameSettings));
	}

	/** A batch uses original slot coordinates and the whole layout's patrol envelope. */
	public EnemyShipFormation(final GameSettings gameSettings, final List<SpawnSlot> slots) {
		this.drawManager = Core.getDrawManager();
		this.logger = Core.getLogger();
		this.enemyShips = new ArrayList<List<EnemyShip>>();
		this.currentDirection = Direction.RIGHT;
		this.movementInterval = 0;
		this.movementPattern = gameSettings.getMovementPattern();
		this.firingPattern = gameSettings.getFiringPattern();
		this.diagonalStepX = X_SPEED;
		this.diagonalStepY = Y_SPEED;
		this.diagonalOffset = 0;
		this.pendingDescent = 0;
		this.nShipsWide = gameSettings.getFormationWidth();
		this.nShipsHigh = gameSettings.getFormationHeight();
		this.shootingInterval = gameSettings.getShootingFrecuency();
		this.shootingVariance = (int) (gameSettings.getShootingFrecuency()
				* SHOOTING_VARIANCE);
		this.baseSpeed = gameSettings.getBaseSpeed();
		this.movementSpeed = this.baseSpeed;
		this.positionX = INIT_POS_X;
		this.positionY = INIT_POS_Y;
		this.shooters = new ArrayList<EnemyShip>();
		this.partialSpawn = slots.size() < gameSettings.getEnemyCount();

		this.logger.info("Initializing " + nShipsWide + "x" + nShipsHigh
				+ " ship formation in (" + positionX + "," + positionY + ")");

		// Each sub-list is a column on the formation.
		for (int i = 0; i < this.nShipsWide; i++)
			this.enemyShips.add(new ArrayList<EnemyShip>());

		GameSettings.FormationLayout layout = gameSettings.getFormationLayout();
		Set<Integer> selected = new HashSet<>();
		for (SpawnSlot slot : slots) {
			if (slot.column() < 0 || slot.column() >= this.nShipsWide || slot.row() < 0 || slot.row() >= this.nShipsHigh
					|| !layout.occupies(slot.column(), slot.row(), this.nShipsWide, this.nShipsHigh)
					|| !selected.add(slot.row() * this.nShipsWide + slot.column()))
				throw new IllegalArgumentException("Batch slots must be distinct positions in the level layout");
			EnemyShip enemy = new EnemyShip(SEPARATION_DISTANCE * slot.column() + positionX
					+ layout.columnOffsetX(slot.column(), this.nShipsWide),
					SEPARATION_DISTANCE * slot.row() + positionY
					+ layout.columnOffsetY(slot.column(), this.nShipsWide) + layout.rowOffsetY(slot.row()),
					slot.spriteType(), slot.health());
			this.enemyShips.get(slot.column()).add(enemy);
			this.originalColumns.put(enemy, slot.column());
			this.shipCount++;
		}

		this.shipWidth = EnemyShip.WIDTH;
		this.shipHeight = EnemyShip.HEIGHT;

		int right = INIT_POS_X;
		int bottom = INIT_POS_Y;
		for (int column = 0; column < this.nShipsWide; column++)
			for (int row = 0; row < this.nShipsHigh; row++)
				if (layout.occupies(column, row, this.nShipsWide, this.nShipsHigh)) {
					right = Math.max(right, INIT_POS_X + SEPARATION_DISTANCE * column
							+ layout.columnOffsetX(column, this.nShipsWide) + this.shipWidth);
					bottom = Math.max(bottom, INIT_POS_Y + SEPARATION_DISTANCE * row
							+ layout.columnOffsetY(column, this.nShipsWide) + layout.rowOffsetY(row) + this.shipHeight);
				}
		this.spawnWidth = right - INIT_POS_X;
		this.spawnHeight = bottom - INIT_POS_Y;
		this.width = this.spawnWidth;
		this.height = this.spawnHeight;

		for (List<EnemyShip> column : this.enemyShips) {
			column.sort(java.util.Comparator.comparingInt(EnemyShip::getPositionY));
			EnemyShip shooter = getNextShooter(column);
			if (shooter != null) this.shooters.add(shooter);
		}
	}

	/**
	 * Associates the formation to a given screen.
	 * 
	 * @param newScreen
	 *            Screen to attach.
	 */
	public final void attach(final Screen newScreen) {
		screen = newScreen;
	}

	/**
	 * Draws every individual component of the formation.
	 */
	public final void draw() {
		for (List<EnemyShip> column : this.enemyShips)
			for (EnemyShip enemyShip : column)
				drawManager.drawEntity(enemyShip, enemyShip.getPositionX(),
						enemyShip.getPositionY());
	}

	/**
	 * Updates the position of the ships.
	 */
	public final void update() {
		if(this.shootingCooldown == null) {
			this.shootingCooldown = this.firingPattern == FiringPattern.RANDOM
					? Core.getVariableCooldown(shootingInterval, shootingVariance)
					: Core.getCooldown(shootingInterval);
			this.shootingCooldown.reset();
		}
		
		if (isEmpty()) {
			moveFormation(0, 0);
			return;
		}
		cleanUp();
        if (this.centeredPatrol) { advanceCenteredPatrol(); return; }
		switch (this.movementPattern) {
		case DIAMOND_PATROL:
		case RECTANGLE_PATROL:
			advanceWallPatrol();
			return;
		case ELLIPSE_PATROL:
		case SERPENTINE_PATROL:
		case FIGURE_EIGHT_PATROL:
		case SIX_POINT_PATROL:
		case MIXED_PATROL:
			advancePatrol();
			return;
		default:
			break;
		}

		int movementX = 0;
		int movementY = 0;
		double remainingProportion = (double) this.shipCount
				/ (this.nShipsHigh * this.nShipsWide);
		this.movementSpeed = this.movementPattern == MovementPattern.DIAGONAL_PATROL
				? DIAGONAL_PATROL_INTERVAL
				: (int) (Math.pow(remainingProportion, 2) * this.baseSpeed)
						+ MINIMUM_SPEED;
		
		movementInterval++;
		if (movementInterval >= this.movementSpeed) {
			movementInterval = 0;
			if (this.movementPattern == MovementPattern.DIAGONAL_PATROL) {
				int step = nextDiagonalPatrolStep();
				moveFormation(step, step);
				return;
			}

			boolean isAtBottom = positionY
					+ this.height > screen.getHeight() - BOTTOM_MARGIN;
			boolean isAtRightSide = positionX
					+ this.width >= screen.getWidth() - SIDE_MARGIN;
			boolean isAtLeftSide = positionX <= SIDE_MARGIN;
			boolean isAtHorizontalAltitude = positionY % DESCENT_DISTANCE == 0;

			if (this.movementPattern == MovementPattern.DIAGONAL) {
				advanceDiagonal(isAtLeftSide, isAtRightSide, isAtBottom);
			} else if (currentDirection == Direction.DOWN) {
				if (isAtHorizontalAltitude)
					if (previousDirection == Direction.RIGHT) {
						currentDirection = Direction.LEFT;
						this.logger.info("Formation now moving left 1");
					} else {
						currentDirection = Direction.RIGHT;
						this.logger.info("Formation now moving right 2");
					}
			} else if (currentDirection == Direction.LEFT) {
				if (isAtLeftSide)
					if (!isAtBottom) {
						previousDirection = currentDirection;
						currentDirection = Direction.DOWN;
						this.logger.info("Formation now moving down 3");
					} else {
						currentDirection = Direction.RIGHT;
						this.logger.info("Formation now moving right 4");
					}
			} else {
				if (isAtRightSide)
					if (!isAtBottom) {
						previousDirection = currentDirection;
						currentDirection = Direction.DOWN;
						this.logger.info("Formation now moving down 5");
					} else {
						currentDirection = Direction.LEFT;
						this.logger.info("Formation now moving left 6");
					}
			}

			if (this.movementPattern == MovementPattern.DIAGONAL) {
				movementX = this.diagonalStepX;
				movementY = this.nextDiagonalStepY(isAtBottom);
			} 
			else if (currentDirection == Direction.RIGHT)
				movementX = X_SPEED;
			else if (currentDirection == Direction.LEFT)
				movementX = -X_SPEED;
			else
				movementY = Y_SPEED;

			moveFormation(movementX, movementY);
		}
	}

	private void moveFormation(final int movementX, final int movementY) {
		positionX += movementX;
		positionY += movementY;

		// Cleans explosions.
		List<EnemyShip> destroyed;
		for (List<EnemyShip> column : this.enemyShips) {
			destroyed = new ArrayList<EnemyShip>();
			for (EnemyShip ship : column) {
				if (ship != null && ship.isFadeFinished()) {
					destroyed.add(ship);
					this.logger.info("Removed enemy "
							+ column.indexOf(ship) + " from column "
							+ this.enemyShips.indexOf(column));
				}
			}
			column.removeAll(destroyed);
		}

		for (List<EnemyShip> column : this.enemyShips)
			for (EnemyShip enemyShip : column) {
				enemyShip.move(movementX, movementY);
				enemyShip.update();
			}
	}

	/** Re-target the current leg from its current position when an outside column dies. */
	private void advanceWallPatrol() {
		boolean diamond = this.movementPattern == MovementPattern.DIAMOND_PATROL;
		int left = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		for (List<EnemyShip> column : this.enemyShips) {
			for (EnemyShip ship : column) {
				if (!ship.isDestroyed()) {
					left = Math.min(left, ship.getPositionX());
					right = Math.max(right, ship.getPositionX() + ship.getWidth());
				}
			}
		}
		if (left == Integer.MAX_VALUE) {
			moveFormation(0, 0);
			return;
		}

		int leftWall = this.patrolOffsetX + SIDE_MARGIN - left;
		int rightWall = this.patrolOffsetX + this.screen.getWidth() - SIDE_MARGIN - right;
		if (this.partialSpawn) {
			leftWall = 0;
			rightWall = this.screen.getWidth() - SIDE_MARGIN - INIT_POS_X - this.spawnWidth;
		}
		double[][] path = diamond ? DIAMOND_PATH : RECTANGLE_PATH;
		double[] end = path[this.wallPatrolLeg + 1];
		// A rectangle's vertical sides keep their horizontal position until the next horizontal leg.
		boolean vertical = !diamond && this.wallPatrolLeg % 2 != 0;
		int targetX = vertical ? this.patrolOffsetX
				: leftWall + (int) Math.round((rightWall - leftWall) * end[0]);
		// Keep the top/bottom vertex for the current leg. A trailing column loss can
		// shift the midpoint behind the formation, but wall endpoints stay live.
		boolean headingToDiamondVertex = diamond && this.wallPatrolLeg % 2 == 0;
		if (headingToDiamondVertex && this.wallPatrolRemaining > 0)
			targetX = this.wallPatrolTargetX;
		int initialHeight = this.spawnHeight;
		int availableDown = Math.max(0,
				this.screen.getHeight() - BOTTOM_MARGIN - INIT_POS_Y - initialHeight);
		int travelY = diamond
				? Math.min(PATROL_HEIGHT, 2 * Math.min(INIT_POS_Y - PATROL_TOP_MARGIN, availableDown))
				: Math.min(PATROL_HEIGHT, availableDown);
		int targetY = (int) Math.round(travelY * end[1]);

		if (this.wallPatrolRemaining == 0) {
			this.wallPatrolRemaining = PATROL_CYCLE_FRAMES / 4;
		} else if (targetX != this.wallPatrolTargetX) {
			// Extend a moving leg as the wall gets farther away to avoid a late, sudden jump.
			this.wallPatrolRemaining += Math.abs(targetX - this.wallPatrolTargetX);
		}
		this.wallPatrolTargetX = targetX;
		this.wallPatrolX += (targetX - this.wallPatrolX) / this.wallPatrolRemaining;
		this.wallPatrolY += (targetY - this.wallPatrolY) / this.wallPatrolRemaining;
		int nextX = (int) Math.round(this.wallPatrolX);
		int nextY = (int) Math.round(this.wallPatrolY);
		moveFormation(nextX - this.patrolOffsetX, nextY - this.patrolOffsetY);
		this.patrolOffsetX = nextX;
		this.patrolOffsetY = nextY;
		this.patrolFrame = (this.patrolFrame + 1) % PATROL_CYCLE_FRAMES;
		if (--this.wallPatrolRemaining == 0)
			this.wallPatrolLeg = (this.wallPatrolLeg + 1) % (path.length - 1);
	}

	private record PatrolPoint(double x, double y) {}

	private PatrolPoint patrolPoint(MovementPattern pattern, double phase) {
		double angle = phase * Math.PI * 2;
		return switch (pattern) {
			case ELLIPSE_PATROL -> new PatrolPoint(0.5 * (1 - Math.cos(angle)), 0.5 * Math.sin(angle));
			case SERPENTINE_PATROL -> new PatrolPoint(0.5 * (1 - Math.cos(3 * angle)), 0.5 * (1 - Math.cos(angle)));
			case FIGURE_EIGHT_PATROL -> new PatrolPoint(0.5 * (1 - Math.cos(angle)), 0.5 * Math.sin(2 * angle));
			case DIAMOND_PATROL, SIX_POINT_PATROL -> {
				double[][] path = pattern == MovementPattern.DIAMOND_PATROL ? DIAMOND_PATH : SIX_POINT_PATH;
				double progress = phase * (path.length - 1);
				int segment = (int) progress;
				double fraction = progress - segment;
				double[] start = path[segment];
				double[] end = path[segment + 1];
				yield new PatrolPoint(start[0] + (end[0] - start[0]) * fraction,
						start[1] + (end[1] - start[1]) * fraction);
			}
			default -> throw new IllegalArgumentException("Expected a campaign patrol pattern: " + pattern);
		};
	}

	private PatrolPoint patrolPointAt(int frame, int cycleFrames) {
		MovementPattern pattern = this.movementPattern == MovementPattern.MIXED_PATROL
				? MIXED_PATROL_PATTERNS[frame / cycleFrames] : this.movementPattern;
		return patrolPoint(pattern, (double) (frame % cycleFrames) / cycleFrames);
	}

	private void advancePatrol() {
		int cycleFrames = switch (this.movementPattern) {
			case SERPENTINE_PATROL -> 1080;
			case FIGURE_EIGHT_PATROL -> 600;
			case SIX_POINT_PATROL -> 540;
			case MIXED_PATROL -> 480;
			default -> PATROL_CYCLE_FRAMES;
		};
		int patternCount = this.movementPattern == MovementPattern.MIXED_PATROL
				? MIXED_PATROL_PATTERNS.length : 1;
		int nextFrame = (this.patrolFrame + 1) % (cycleFrames * patternCount);
		MovementPattern activePattern = this.movementPattern == MovementPattern.MIXED_PATROL
				? MIXED_PATROL_PATTERNS[nextFrame / cycleFrames] : this.movementPattern;
		PatrolPoint next = patrolPointAt(nextFrame, cycleFrames);
		int initialHeight = this.spawnHeight;
		int availableDown = Math.max(0,
				this.screen.getHeight() - BOTTOM_MARGIN - INIT_POS_Y - initialHeight);
		int travelY = switch (activePattern) {
			case DIAMOND_PATROL, ELLIPSE_PATROL, FIGURE_EIGHT_PATROL ->
				Math.min(PATROL_HEIGHT, 2 * Math.min(INIT_POS_Y - PATROL_TOP_MARGIN, availableDown));
			default -> Math.min(PATROL_HEIGHT, availableDown);
		};
		int nextY = (int) Math.round(travelY * next.y());
		int nextX;
		if (activePattern == MovementPattern.ELLIPSE_PATROL) {
			int initialWidth = this.spawnWidth;
			int travelX = Math.min(PATROL_WIDTH, Math.max(0,
					this.screen.getWidth() - SIDE_MARGIN - INIT_POS_X - initialWidth));
			nextX = (int) Math.round(travelX * next.x());
		} else {
			int left = Integer.MAX_VALUE;
			int right = Integer.MIN_VALUE;
			for (List<EnemyShip> column : this.enemyShips) {
				for (EnemyShip ship : column) {
					if (!ship.isDestroyed()) {
						left = Math.min(left, ship.getPositionX());
						right = Math.max(right, ship.getPositionX() + ship.getWidth());
					}
				}
			}
			if (left == Integer.MAX_VALUE) {
				moveFormation(0, 0);
				return;
			}

			int leftWall = this.patrolOffsetX + SIDE_MARGIN - left;
			int rightWall = this.patrolOffsetX + this.screen.getWidth() - SIDE_MARGIN - right;
			if (this.partialSpawn) {
				leftWall = 0;
				rightWall = this.screen.getWidth() - SIDE_MARGIN - INIT_POS_X - this.spawnWidth;
			}
			int target = leftWall + (int) Math.round((rightWall - leftWall) * next.x());
			int direction = Double.compare(next.x(), patrolPointAt(this.patrolFrame, cycleFrames).x());
			// A shrinking formation can move the target behind us. Keep the current
			// horizontal direction and limit catch-up movement to a few pixels per update.
			int delta = target - this.patrolOffsetX;
			int step = switch (direction) {
				case 1 -> Math.max(0, Math.min(4, delta));
				case -1 -> Math.min(0, Math.max(-4, delta));
				default -> 0;
			};
			nextX = this.patrolOffsetX + step;
			boolean atTurn = (direction > 0 && next.x() == 1) || (direction < 0 && next.x() == 0);
			if (atTurn && nextX != target) {
				// A late column loss can extend the leg. Reach the wall before advancing
				// the route phase or switching to the next stage 9 pattern.
				moveFormation(step, 0);
				this.patrolOffsetX = nextX;
				return;
			}
		}

		moveFormation(nextX - this.patrolOffsetX, nextY - this.patrolOffsetY);
		this.patrolOffsetX = nextX;
		this.patrolOffsetY = nextY;
		this.patrolFrame = nextFrame;
	}

	private int nextDiagonalPatrolStep() {
		int nextOffset = Math.max(0, Math.min(DIAGONAL_PATROL_DISTANCE,
				this.diagonalPatrolOffset + this.diagonalPatrolStep));
		int stepY = nextOffset - this.diagonalPatrolOffset;
		this.diagonalPatrolOffset = nextOffset;
		if (nextOffset == 0 || nextOffset == DIAGONAL_PATROL_DISTANCE)
			this.diagonalPatrolStep = -this.diagonalPatrolStep;
		return stepY;
	}

	/**
	 * Diagonal movement (Team A1): the whole formation keeps its spacing and
	 * moves sideways and up and down at the same time. Touching a side
	 * reverses the horizontal direction and makes the formation sink a bit,
	 * like the classic movement does.
	 * 
	 * @param isAtLeftSide
	 *            True if the formation touches the left margin.
	 * @param isAtRightSide
	 *            True if the formation touches the right margin.
	 * @param isAtBottom
	 *            True if the formation reached the lower boundary.
	 */
	private void advanceDiagonal(final boolean isAtLeftSide,
			final boolean isAtRightSide, final boolean isAtBottom) {
		if (isAtLeftSide && this.diagonalStepX < 0) {
			this.diagonalStepX = X_SPEED;
			if (!isAtBottom)
				this.pendingDescent += DIAGONAL_DESCENT;
		} else if (isAtRightSide && this.diagonalStepX > 0) {
			this.diagonalStepX = -X_SPEED;
			if (!isAtBottom)
				this.pendingDescent += DIAGONAL_DESCENT;
		}
	}

	/**
	 * Vertical step of the diagonal movement: a zig-zag between the top of
	 * the range and DIAGONAL_RANGE pixels below it, plus the sinking after
	 * touching a side. The formation never moves down once it is at the
	 * lower boundary.
	 * 
	 * @param isAtBottom
	 *            True if the formation reached the lower boundary.
	 * @return Pixels to move down, negative to move up.
	 */
	private int nextDiagonalStepY(final boolean isAtBottom) {
		if (isAtBottom) {
			this.pendingDescent = 0;
			return 0;
		}
		int nextOffset = this.diagonalOffset + this.diagonalStepY;
		if (nextOffset > DIAGONAL_RANGE || nextOffset < 0)
			this.diagonalStepY = -this.diagonalStepY;
		this.diagonalOffset += this.diagonalStepY;
		int stepY = this.diagonalStepY;
		if (this.pendingDescent > 0) {
			stepY += Y_SPEED;
			this.pendingDescent -= Y_SPEED;
		}
		return stepY;
	}
	
	/**
	 * Removes destroyed ships from the formation. Used by the game over
	 * sequence, while the formation is no longer updated.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 */
	public final void removeDestroyed() {
		List<EnemyShip> destroyed;
		for (List<EnemyShip> column : this.enemyShips) {
			destroyed = new ArrayList<EnemyShip>();
			for (EnemyShip ship : column) {
				if (ship != null && ship.isDestroyed()) {
					destroyed.add(ship);
					this.logger.info("Removed enemy "
							+ column.indexOf(ship) + " from column "
							+ this.enemyShips.indexOf(column));
				}
			}
			column.removeAll(destroyed);
		}
	}

	/**
	 * Takes every remaining ship in the lowest row out of the formation, so
	 * the game over sequence can animate them on its own.
	 * AUTHORED BY: VFX TEAM (Effection)
	 * Any further inquiries please contact us.
	 *
	 * @return Ships of the lowest row, empty if no ships were left.
	 */
	public final List<EnemyShip> removeBottomRow() {
		List<EnemyShip> bottomRow = new ArrayList<EnemyShip>();
		int bottomY = Integer.MIN_VALUE;
		for (EnemyShip enemyShip : this)
			if (!enemyShip.isDestroyed())
				bottomY = Math.max(bottomY, enemyShip.getPositionY());
		if (bottomY == Integer.MIN_VALUE)
			return bottomRow;

		for (EnemyShip enemyShip : this)
			if (!enemyShip.isDestroyed()
					&& enemyShip.getPositionY() == bottomY)
				bottomRow.add(enemyShip);
		for (List<EnemyShip> column : this.enemyShips)
			column.removeAll(bottomRow);
		this.shipCount -= bottomRow.size();
		return bottomRow;
	}

	/**
	 * Cleans empty columns, adjusts the width and height of the formation.
	 */
	private void cleanUp() {
		int maxColumn = 0;
		int minPositionY = Integer.MAX_VALUE;
		for (List<EnemyShip> column : this.enemyShips) {
			if (!column.isEmpty()) {
				// Height of this column
				int columnSize = column.get(column.size() - 1).positionY
						- this.positionY + this.shipHeight;
				maxColumn = Math.max(maxColumn, columnSize);
				minPositionY = Math.min(minPositionY, column.get(0)
						.getPositionY());
			}
		}
		this.enemyShips.removeIf(List::isEmpty);

		int leftMostPoint = 0;
		int rightMostPoint = 0;
		
		for (List<EnemyShip> column : this.enemyShips) {
			if (!column.isEmpty()) {
				if (leftMostPoint == 0)
					leftMostPoint = column.get(0).getPositionX();
				rightMostPoint = column.get(0).getPositionX();
			}
		}

		this.width = rightMostPoint - leftMostPoint + this.shipWidth;
		this.height = maxColumn;

		this.positionX = leftMostPoint;
		this.positionY = minPositionY;
	}

	/**
	 * Shoots a bullet downwards.
	 * 
	 * @param bullets
	 *            Bullets set to add the bullet being shot.
	 */
	public final void shoot(final Set<Bullet> bullets) {
		if (!this.shooters.isEmpty() && this.shootingCooldown != null
				&& this.shootingCooldown.checkFinished()) {
			EnemyShip shooter = nextShooter();
			this.shootingCooldown.reset();
			bullets.add(BulletPool.getBullet(shooter.getPositionX()
					+ shooter.width / 2, shooter.getPositionY(), BULLET_SPEED));
		}
	}

	/** Advance only when a shot is emitted; missing groups are skipped in the same turn. */
	private EnemyShip nextShooter() {
		FiringPattern pattern = this.firingPattern;
		if (pattern == FiringPattern.PATROL_SEQUENCE) {
			pattern = switch (this.patrolFrame / 480) {
				case 0 -> FiringPattern.LEFT_TO_RIGHT;
				case 1 -> FiringPattern.ALTERNATING_SIDES;
				default -> FiringPattern.CENTER_WINGS;
			};
		}
		if (pattern == FiringPattern.RANDOM)
			return this.shooters.get((int) (Math.random() * this.shooters.size()));
		int groupCount = switch (pattern) {
			case ALTERNATING_SIDES, CENTER_WINGS -> 2;
			default -> this.nShipsWide;
		};
		for (int attempt = 0; attempt < groupCount; attempt++) {
			int step = this.firingStep % groupCount;
			this.firingStep = (step + 1) % groupCount;
			int column = switch (pattern) {
				case OUTSIDE_IN -> step % 2 == 0 ? step / 2 : this.nShipsWide - 1 - step / 2;
				case INSIDE_OUT -> this.nShipsWide % 2 == 0
						? (step % 2 == 0 ? this.nShipsWide / 2 - 1 - step / 2 : this.nShipsWide / 2 + step / 2)
						: (step % 2 == 0 ? this.nShipsWide / 2 + step / 2 : this.nShipsWide / 2 - (step + 1) / 2);
				default -> step;
			};
			List<EnemyShip> candidates = new ArrayList<>();
			for (EnemyShip shooter : this.shooters) {
				int original = this.originalColumns.get(shooter);
				int group = switch (pattern) {
					case ALTERNATING_SIDES -> original < this.nShipsWide / 2 ? 0 : 1;
					case CENTER_WINGS -> original >= this.nShipsWide / 3 && original < 2 * this.nShipsWide / 3 ? 0 : 1;
					default -> original;
				};
				if (group == column)
					candidates.add(shooter);
			}
			if (!candidates.isEmpty())
				return candidates.get((int) (Math.random() * candidates.size()));
		}
		throw new IllegalStateException("No exposed shooter belongs to a campaign firing group");
	}

	/**
	 * Destroys a ship.
	 * 
	 * @param destroyedShip
	 *            Ship to be destroyed.
	 */
	public final void destroy(final EnemyShip destroyedShip) {
		for (List<EnemyShip> column : this.enemyShips)
			for (int i = 0; i < column.size(); i++)
				if (column.get(i).equals(destroyedShip)) {
					column.get(i).destroy();
					this.logger.info("Destroyed ship in ("
							+ this.enemyShips.indexOf(column) + "," + i + ")");
				}

		// Updates the list of ships that can shoot the player.
		if (this.shooters.contains(destroyedShip)) {
			int destroyedShipIndex = this.shooters.indexOf(destroyedShip);
			int destroyedShipColumnIndex = -1;

			for (List<EnemyShip> column : this.enemyShips)
				if (column.contains(destroyedShip)) {
					destroyedShipColumnIndex = this.enemyShips.indexOf(column);
					break;
				}

			EnemyShip nextShooter = getNextShooter(this.enemyShips
					.get(destroyedShipColumnIndex));

			if (nextShooter != null)
				this.shooters.set(destroyedShipIndex, nextShooter);
			else {
				this.shooters.remove(destroyedShipIndex);
				this.logger.info("Shooters list reduced to "
						+ this.shooters.size() + " members.");
			}
		}

		this.shipCount--;
	}

	/**
	 * Gets the ship on a given column that will be in charge of shooting.
	 * 
	 * @param column
	 *            Column to search.
	 * @return New shooter ship.
	 */
	public final EnemyShip getNextShooter(final List<EnemyShip> column) {
		Iterator<EnemyShip> iterator = column.iterator();
		EnemyShip nextShooter = null;
		while (iterator.hasNext()) {
			EnemyShip checkShip = iterator.next();
			if (checkShip != null && !checkShip.isDestroyed())
				nextShooter = checkShip;
		}

		return nextShooter;
	}

	/**
	 * Returns an iterator over the ships in the formation.
	 * 
	 * @return Iterator over the enemy ships.
	 */
	@Override
	public final Iterator<EnemyShip> iterator() {
		Set<EnemyShip> enemyShipsList = new HashSet<EnemyShip>();

		for (List<EnemyShip> column : this.enemyShips)
			for (EnemyShip enemyShip : column)
				enemyShipsList.add(enemyShip);

		return enemyShipsList.iterator();
	}

	/**
	 * Checks if there are any ships remaining.
	 * 
	 * @return True when all ships have been destroyed.
	 */
	public final boolean isEmpty() {
		return this.shipCount <= 0;
	}
}
