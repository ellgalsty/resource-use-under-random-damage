import java.io.IOException;
import java.io.PrintWriter;
import java.util.Random;

public class Model {
    public static final double GROWTH_RATE = 1.0; // r: how quickly the resource naturally replenishes
    public static final double K = 1.0; // carrying capacity
    public static final double H_L = 0.1; //extraction rate of the low-use strategy
    public static final double H_H = 0.5; // extraction rate of the high-use strategy.
    public static final double V = 1.0; // value rate, how valuable the resource is
    public static final double C = 0.7; //cost per unit
    public static final double KAPPA = 1.0; // k: how quickly people switch strategies in response to a payoff difference
    public static final double LAMBDA = 0.2; // damage-event rate

    public static final double R0 = 0.8; //starting resource amount
    public static final double X0 = 0.5; // starting share using the low-use strategy
    public static final double T = 100.0; //time at which each simulation stops
    public static final double R_CRIT = 0.2 * K; //	low-resource threshold used to count depletion events
    public static final double MAX_DT = 0.1; // max numerical step for midpoint integration
    public static final double STEP_SCALE = 0.25; // multiplies the numerical step. could be 0.5 for smaller steps
    public static final int RUNS = 1000; // repetitions for each nonzero damage severity
    public static final long SEED = 67890L;

    public static void main(String[] args) throws IOException {
        final double[] damages = new double[]{0.0, 0.1, 0.3, 0.5};

        try (PrintWriter csv = new PrintWriter("results.csv")) {
            csv.println("damage,runs,mean_resource,mean_low_use,mean_high_use,crossings,T,threshold,seed" + ",sd_resource,sd_strategy_share,mean_time_below_threshold");

            for (double damage : damages) {
                final int count = damage == 0.0 ? 1 : RUNS;
                final Random seeds = new Random(SEED);

                double meanR = 0.0;
                double meanX = 0.0;
                double squaredDiffR = 0.0;
                double squaredDiffX = 0.0;
                int depletedCount = 0;
                double totalTimeBelowThreshold = 0.0;

                for (int run = 0; run < count; run++) {
                    final Random random = new Random(seeds.nextLong());
                    final SimulationResult result = simulate(damage, random);

                    // lets update the means and variance sums after each run
                    final double deltaR = result.state[0] - meanR;
                    final double deltaX = result.state[1] - meanX;
                    meanR += deltaR / (run + 1);
                    meanX += deltaX / (run + 1);
                    squaredDiffR += deltaR * (result.state[0] - meanR);
                    squaredDiffX += deltaX * (result.state[1] - meanX);

                    if (result.timeBelowThreshold > 0.0) {
                        depletedCount++;
                        totalTimeBelowThreshold += result.timeBelowThreshold;
                    }
                }

                final double sdR = count > 1 ? Math.sqrt(squaredDiffR / (count - 1)) : Double.NaN;
                // high-use share is 1 - x, so both strategy shares have the same sd
                final double sdX = count > 1 ? Math.sqrt(squaredDiffX / (count - 1)) : Double.NaN;
                final double meanTimeBelowThreshold = depletedCount > 0 ? totalTimeBelowThreshold / depletedCount : Double.NaN;

                System.out.println("damage = " + damage);
                System.out.println("runs = " + count);
                System.out.printf("mean final resource = %.4f%n", meanR);
                System.out.printf("mean final low-use share = %.4f%n", meanX);
                System.out.printf("mean final high-use share = %.4f%n", 1.0 - meanX);
                if (count > 1) {
                    System.out.printf("SD of final resource = %.4f%n", sdR);
                    System.out.printf("SD of each final strategy share = %.4f%n", sdX);
                }
                System.out.printf("runs below threshold = %d/%d (%.1f%%)%n", depletedCount, count, 100.0 * depletedCount / count);
                if (depletedCount > 0) {
                    System.out.printf("mean time below threshold in those runs = %.4f%n", meanTimeBelowThreshold);
                }
                System.out.println();

                // save one summary row for this damage severity
                csv.println(damage + "," + count + "," + meanR + "," + meanX
                        + "," + (1.0 - meanX) + "," + depletedCount
                        + "," + T + "," + R_CRIT + "," + SEED
                        + "," + (count > 1 ? sdR : "") + "," + (count > 1 ? sdX : "")
                        + "," + (depletedCount > 0 ? meanTimeBelowThreshold : ""));
            }

            if (csv.checkError()) throw new IOException("Could not write results.csv");
        }

        System.out.println("Saved: " + new java.io.File("results.csv").getAbsolutePath());
    }

    // state[0] = resource R, state[1] = low-use share x
    public static double[] meanField(double[] state) {
        final double R = state[0];
        final double x = state[1];

        final double payoffL = V * H_L * R - C * H_L;
        final double payoffH = V * H_H * R - C * H_H;

        final double dR = GROWTH_RATE * R * (1.0 - R / K) - R * (H_L * x + H_H * (1.0 - x));

        final double dx = KAPPA * x * (1.0 - x) * (payoffL - payoffH);

        return new double[]{dR, dx};
    }

    public static double[] explicitMidpointStep(double[] state, double dt) {
        final double[] k1 = meanField(state);
        final double[] k2 = meanField(addScaled(state, k1, dt / 2.0));

        return addScaled(state, k2, dt);
    }

    private static double[] addScaled(double[] state, double[] vector, double factor) {
        final double[] result = new double[state.length];

        for (int i = 0; i < state.length; i++) {
            result[i] = state[i] + factor * vector[i];
        }

        return result;
    }

    public static double waitingTime(Random random) {
        double u = random.nextDouble();

        // log(0) is not defined sooo:
        while (u == 0.0) u = random.nextDouble();

        return -Math.log(u) / LAMBDA;
    }

    public static SimulationResult simulate(double damage, Random random) {
        double[] state = new double[]{R0, X0};
        double time = 0.0;
        double timeBelowThreshold = 0.0;

        while (time < T) {
            final double tau = damage == 0.0 ? T - time : waitingTime(random);

            final double eventTime = time + tau;
            final double endTime = Math.min(eventTime, T);
            final double stepSize = STEP_SCALE * Math.min(MAX_DT, tau / 10.0);

            if (endTime <= time) throw new IllegalStateException("Time did not advance.");

            // solve the equations until the next event or T
            while (time < endTime) {
                final double nextTime = Math.min(time + stepSize, endTime);
                final double dt = nextTime - time;

                if (dt <= 0.0) throw new IllegalStateException("Step is too small.");

                final double previousR = state[0];
                state = explicitMidpointStep(state, dt);
                time = nextTime;

                checkState(state);

                final double nextR = state[0];
                final boolean belowBefore = previousR < R_CRIT;
                final boolean belowAfter = nextR < R_CRIT;
                if (belowBefore && belowAfter) {
                    timeBelowThreshold += dt;
                } else if (belowBefore || belowAfter) {
                    // estimate the crossing time from the resource at both ends of the step
                    final double belowR = Math.min(previousR, nextR);
                    timeBelowThreshold += dt * (R_CRIT - belowR) / Math.abs(nextR - previousR);
                }
            }

            // damage changes R instantly, but leaves x unchanged
            if (damage > 0.0 && eventTime < T) {
                state[0] *= 1.0 - damage;
            }
        }

        return new SimulationResult(state, timeBelowThreshold);
    }

    public static void checkState(double[] state) {
        if (!Double.isFinite(state[0]) || !Double.isFinite(state[1])
                || state[0] < 0.0 || state[0] > K
                || state[1] < 0.0 || state[1] > 1.0) {
            throw new IllegalStateException("Invalid state. Try a smaller numerical step.");
        }
    }

    public static class SimulationResult {
        public final double[] state; // [Final resource, Final low-use share]
        public final double timeBelowThreshold;

        public SimulationResult(double[] state, double timeBelowThreshold) {
            this.state = state;
            this.timeBelowThreshold = timeBelowThreshold;
        }
    }
}
