# Resource Use Under Random Damage

Math Modeling Applications final project. The simulation examines how random damage affects a shared resource, the share of users choosing low extraction, and the frequency and duration of shortages.

[Read the report](Report.pdf).

## Run the simulation and plots

The project was tested with Java 17 and Python 3 with Matplotlib. Run these commands from the repository root.

```sh
cd FinalProjectMMA
javac -d out src/Model.java
java -cp out Model
python3 plot_results.py
```

The Java model writes `results.csv`. The plotting script reads the CSV and saves both figures in the same folder. To plot the saved results, run only the Python command after changing directories.
