#include <z3.h>
#include <stdlib.h>
#include <string.h>

static Z3_context context = 0;

static void ignore_error(Z3_context c, Z3_error_code e) { (void)c; (void)e; }

/* Evaluate SMT-LIB text and return Z3's printed answer. The context is kept between calls. */
__attribute__((export_name("z3_eval")))
const char *z3_eval(const char *commands) {
    if (!context) {
        Z3_config config = Z3_mk_config();
        context = Z3_mk_context(config);
        Z3_del_config(config);
        Z3_set_error_handler(context, ignore_error);
    }
    return Z3_eval_smtlib2_string(context, commands);
}

__attribute__((export_name("z3_reset")))
void z3_reset(void) {
    if (context) { Z3_del_context(context); context = 0; }
}

__attribute__((export_name("z3_alloc")))
void *z3_alloc(int size) { return malloc(size); }

__attribute__((export_name("z3_free")))
void z3_free(void *pointer) { free(pointer); }
