# Документ «древа понятий» читается Gson из assets/gegel-dialektika.json
# без @SerializedName: имена полей должны пережить R8.
-keep class su.sv.shpargalki.domain.model.DialecticsDocument { *; }
-keep class su.sv.shpargalki.domain.model.DialecticsNode { *; }
