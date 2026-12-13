; Logcat
(date) @comment
(time) @comment
(pid) @number
(tid) @number
(tag) @entity.name.tag
(level_verbose) @comment
(level_debug) @keyword
(level_info) @string
(level_warn) @constant
(level_error) @error
(level_fatal) @invalid

(logcat_line level: (level_error) message: (message) @error)
(logcat_line level: (level_fatal) message: (message) @error)
(logcat_line level: (level_warn) message: (message) @constant)
(logcat_brief_line level: (level_error) message: (message) @error)
(logcat_brief_line level: (level_warn) message: (message) @constant)

; Stacktraces
"at" @keyword
(frame_method) @function
(frame_location) @string.special
(more_frames) @comment
"Caused by:" @exception
(caused_by (message) @type)
(exception) @type

; Build
"e:" @error
"w:" @constant
(build_error (message) @error)
(task) @entity.name.section
((build_result) @string (#match? @string "^BUILD SUCCESSFUL"))
((build_result) @error (#match? @error "^(BUILD FAILED|FAILURE|FATAL)"))
(separator) @comment
