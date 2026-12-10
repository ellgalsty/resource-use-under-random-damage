import csv
import matplotlib.pyplot as plt

# Read the latest results exported by Java.
with open("results.csv", newline="") as file:
    rows = list(csv.DictReader(file))

damages = [float(row["damage"]) for row in rows]
mean_resource = [float(row["mean_resource"]) for row in rows]
resource_sd = [float(row.get("sd_resource") or "nan") for row in rows]
low_use = [float(row["mean_low_use"]) for row in rows]
strategy_sd = [100 * float(row.get("sd_strategy_share") or "nan") for row in rows]
runs = [int(row["runs"]) for row in rows]
crossings = [int(row["crossings"]) for row in rows]
mean_shortage_time = [float(row.get("mean_time_below_threshold") or "nan") for row in rows]
T = float(rows[0]["T"])
threshold = float(rows[0]["threshold"])

low_percent = [100 * x for x in low_use]
high_percent = [100 * (1 - x) for x in low_use]
crossing_percent = [
    100 * count / total for count, total in zip(crossings, runs)
]

labels = [f"{d:.0%}" for d in damages]
purple = "#7959C0"
yellow = "#F4D32B"

plt.rcParams.update({
    "font.size": 12,
    "axes.spines.top": False,
    "axes.spines.right": False
})

# Graph 1: final strategy shares and resource level.
fig, (ax, resource_ax) = plt.subplots(1, 2, figsize=(8.5, 3.9))

ax.bar(labels, low_percent, color=purple, width=0.6, label="Low use")
ax.bar(labels, high_percent, bottom=low_percent,
       color=yellow, width=0.6, label="High use")
ax.errorbar(labels, low_percent, yerr=strategy_sd, fmt="none", color="black", capsize=4)

for i in range(len(damages)):
    ax.text(i, low_percent[i] / 2, f"{low_percent[i]:.1f}%",
            ha="center", va="center", color="white", weight="bold", fontsize=10)
    ax.text(i, 100 - high_percent[i] / 3,
            f"{high_percent[i]:.1f}%",
            ha="center", va="center", color="black", weight="bold", fontsize=10)

ax.set_title("Final strategy shares", pad=30)
ax.legend(loc="lower center", bbox_to_anchor=(0.5, 1.01),
          ncol=2, frameon=False)
ax.set_xlabel("Damage per event")
ax.set_ylabel("Mean share (%)")
ax.set_ylim(0, 100)

resource_ax.errorbar(labels, mean_resource, yerr=resource_sd, fmt="o",
                     color=purple, ecolor="black", capsize=4)
resource_ax.set_title("Final resource level", pad=30)
resource_ax.set_xlabel("Damage per event")
resource_ax.set_ylabel("Mean resource (capacity = 1)")
resource_ax.set_ylim(0, 1)

fig.text(0.5, 0.025,
         f"Final values at T = {T:g}. Error bars show one sample standard deviation.",
         ha="center", fontsize=10)
fig.tight_layout(rect=(0, 0.06, 1, 1), w_pad=2)
fig.savefig("strategy_shares.png", dpi=250, facecolor="white")

# Graph 2: shortage frequency and duration.
fig, (ax, duration_ax) = plt.subplots(1, 2, figsize=(8.5, 3.9))

ax.bar(labels, crossing_percent, color=purple, width=0.6)

for i in range(len(damages)):
    ax.text(i, crossing_percent[i] + 2,
            f"{crossing_percent[i]:.1f}%\n({crossings[i]}/{runs[i]})",
            ha="center", va="bottom", fontsize=10)

ax.set_title(f"Runs that fell below {threshold:g}", pad=12)
ax.set_xlabel("Damage per event")
ax.set_ylabel("Share of runs (%)")
ax.set_ylim(0, 100)

duration_ax.bar(labels, mean_shortage_time, color=purple, width=0.6)
for label, duration in zip(labels, mean_shortage_time):
    if duration > 0:
        duration_ax.annotate(f"{duration:.3f}", (label, duration),
                             xytext=(0, 4), textcoords="offset points",
                             ha="center", va="bottom", fontsize=10)
    else:
        duration_ax.text(label, 0.025, "N/A", transform=duration_ax.get_xaxis_transform(),
                         ha="center", va="bottom", fontsize=10)

duration_ax.set_title("Average shortage time", pad=12)
duration_ax.set_xlabel("Damage per event")
duration_ax.set_ylabel("Simulation time units")
duration_ax.margins(y=0.18)
duration_ax.set_ylim(bottom=0)
duration_ax.set_xlim(-0.5, len(labels) - 0.5)

fig.tight_layout(w_pad=2)
fig.savefig("threshold_crossings.png", dpi=250, facecolor="white")

plt.show()
