# WikiLink и WikiExternalLink сериализуются Gson в Room (избранное и кэш)
# без @SerializedName: имена полей должны пережить R8.
-keep class su.sv.wiki.domain.model.WikiLink { *; }
-keep class su.sv.wiki.domain.model.WikiExternalLink { *; }
