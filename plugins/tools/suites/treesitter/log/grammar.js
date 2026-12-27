/**
 * Tree-sitter-Grammatik für Logs in CodeForge Mobile: Logcat (threadtime und brief), Java-/Kotlin-Stacktraces,
 * Gradle- und Kotlin-Compiler-Ausgaben. Zeilenorientiert und fehlertolerant: Was nichts Bekanntes ist, wird zur
 * `plain_line` (niedrigste lexikalische Priorität).
 */
const LINE = /[^\r\n]+/;

module.exports = grammar({
  name: 'log',
  extras: _ => [/[ \t]/],

  rules: {
    source_file: $ => seq(repeat(seq(optional($._line), $._newline)), optional($._line)),

    _newline: _ => /\r?\n/,

    _line: $ => choice(
      $.logcat_line,
      $.logcat_brief_line,
      $.stack_frame,
      $.more_frames,
      $.caused_by,
      $.exception,
      $.build_error,
      $.build_warning,
      $.task,
      $.build_result,
      $.separator,
      $.plain_line,
    ),

    // 12-13 02:27:58.084 29432 29432 D Tag: Nachricht
    logcat_line: $ => seq(
      field('date', $.date),
      field('time', $.time),
      field('pid', $.pid),
      field('tid', $.tid),
      field('level', $._level),
      field('tag', $.tag),
      ':',
      optional(field('message', $.message)),
    ),

    // D/Tag( 1234): Nachricht
    logcat_brief_line: $ => seq(
      field('level', $._level_slash),
      field('tag', alias(/[^(\r\n]+/, $.tag)),
      '(',
      field('pid', $.pid),
      ')',
      ':',
      optional(field('message', $.message)),
    ),

    date: _ => token(prec(3, /\d{2,4}-\d\d(-\d\d)?/)),
    time: _ => /\d\d:\d\d:\d\d(\.\d+)?/,
    pid: _ => /\d+/,
    tid: _ => /\d+/,
    tag: _ => /[^:\r\n]+/,
    message: _ => LINE,

    _level: $ => choice($.level_verbose, $.level_debug, $.level_info, $.level_warn, $.level_error, $.level_fatal),
    level_verbose: _ => 'V',
    level_debug: _ => 'D',
    level_info: _ => 'I',
    level_warn: _ => 'W',
    level_error: _ => 'E',
    level_fatal: _ => choice('F', 'A'),

    _level_slash: $ => choice(
      alias(token(prec(3, 'V/')), $.level_verbose),
      alias(token(prec(3, 'D/')), $.level_debug),
      alias(token(prec(3, 'I/')), $.level_info),
      alias(token(prec(3, 'W/')), $.level_warn),
      alias(token(prec(3, 'E/')), $.level_error),
      alias(token(prec(3, /[FA]\//)), $.level_fatal),
    ),

    //     at com.example.Foo.bar(Foo.kt:42)
    stack_frame: $ => seq(
      alias(token(prec(3, /at\s/)), 'at'),
      field('method', $.frame_method),
      '(',
      optional(field('location', $.frame_location)),
      ')',
    ),
    frame_method: _ => /[\w$.<>\/-]+/,
    frame_location: _ => /[^()\r\n]+/,

    more_frames: _ => token(prec(3, /\.\.\. \d+ more/)),
    caused_by: $ => seq(alias(token(prec(3, 'Caused by:')), 'Caused by:'), optional($.message)),
    exception: _ => token(prec(2, /([a-z_][\w$]*\.)+[A-Z][\w$]*(Exception|Error|Throwable)(:[^\r\n]*)?/)),

    // e: file:///…/Main.kt:12:5 Unresolved reference
    build_error: $ => seq(alias(token(prec(3, /(e|error):\s/)), 'e:'), optional($.message)),
    build_warning: $ => seq(alias(token(prec(3, /(w|warning):\s/)), 'w:'), optional($.message)),
    task: _ => token(prec(3, /> Task :[^\r\n]+/)),
    build_result: _ => token(prec(3, /(BUILD SUCCESSFUL|BUILD FAILED|FAILURE: |FATAL EXCEPTION)[^\r\n]*/)),
    separator: _ => token(prec(3, /-{3,}[^\r\n]*/)),

    plain_line: _ => token(prec(-1, LINE)),
  },
});
