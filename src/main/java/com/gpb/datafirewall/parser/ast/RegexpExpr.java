package com.gpb.datafirewall.parser.ast;

/** SQL REGEXP predicate. NOT REGEXP is represented by NotExpr(RegexpExpr). */
public final class RegexpExpr implements Expr {
    public final Expr value;
    public final Expr pattern;

    public RegexpExpr(Expr value, Expr pattern) {
        this.value = value;
        this.pattern = pattern;
    }
}
