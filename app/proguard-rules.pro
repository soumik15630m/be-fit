# Gson reads the saved state, v1 backups and in-progress walks by field name.
# Keep generic collection types and constructors that initialize missing values.
-keepattributes Signature
-keep class com.repform.app.Store,
            com.repform.app.LoadChoice,
            com.repform.app.BulkLoads,
            com.repform.app.Prefs,
            com.repform.app.Kit,
            com.repform.app.Plan,
            com.repform.app.TrainingBlock,
            com.repform.app.Move,
            com.repform.app.SetGoal,
            com.repform.app.DropGoal,
            com.repform.app.TemplateVersion,
            com.repform.app.Exercise,
            com.repform.app.Session,
            com.repform.app.Item,
            com.repform.app.Timer,
            com.repform.app.Intervals,
            com.repform.app.Day,
            com.repform.app.Habit,
            com.repform.app.Reminder,
            com.repform.app.ScaleReading,
            com.repform.app.SleepTimes,
            com.repform.app.MetricGoal,
            com.repform.app.Cardio,
            com.repform.app.Fix,
            com.repform.app.Pulse,
            com.repform.app.Meal,
            com.repform.app.Batch,
            com.repform.app.FoodLabel,
            com.repform.app.Portion,
            com.repform.app.Drink,
            com.repform.app.Pic,
            com.repform.app.WalkGoal,
            com.repform.app.Walk {
    <fields>;
    <init>(...);
}
