/*
 * This file is part of GumTree.
 *
 * GumTree is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * GumTree is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GumTree.  If not, see <http://www.gnu.org/licenses/>.
 *
 * Copyright 2026 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.groovy;

import com.github.gumtreediff.io.LineReader;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import org.codehaus.groovy.ast.*;
import org.codehaus.groovy.ast.expr.*;
import org.codehaus.groovy.ast.stmt.*;
import org.codehaus.groovy.syntax.Token;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.github.gumtreediff.tree.TypeSet.type;

/**
 * Converts the AST of a Groovy file. The labels are the source text of the leaves. The nodes that
 * Groovy adds to the AST without a counterpart in the source, such as the implicit {@code this} of a
 * call, are left out, and so are the wrappers that do not add information.
 */
class GroovyTreeVisitor extends CodeVisitorSupport {
    private final TreeContext context = new TreeContext();
    private final Deque<Tree> parents = new ArrayDeque<>();
    private final String text;
    private final LineReader lines;
    private ModuleNode module;
    /** The node being visited: Groovy visits some nodes twice, also as an instance of their superclass. */
    private ASTNode current;

    GroovyTreeVisitor(String text, LineReader lines) {
        this.text = text;
        this.lines = lines;
    }

    TreeContext build(ModuleNode module) {
        this.module = module;
        Tree root = context.createTree(type("Module"));
        root.setPos(0);
        root.setLength(text.length());
        context.setRoot(root);
        parents.push(root);
        if (module.getPackage() != null)
            leaf(module.getPackage());
        module.getImports().forEach(this::leaf);
        module.getStarImports().forEach(this::leaf);
        module.getStaticImports().values().forEach(this::leaf);
        module.getStaticStarImports().values().forEach(this::leaf);
        for (ClassNode c : module.getClasses())
            if (!c.isScript() && c.getOuterClass() == null)
                visitClass(c);
        module.getMethods().forEach(this::visitMethod);
        module.getStatementBlock().getStatements().forEach(s -> s.visit(this));
        for (Tree t : root.postOrder())
            fixPosition(t);
        GroovyComments.add(root, text);
        return context;
    }

    /**
     * Puts the children in the order of the source, which the visits do not always follow, and extends the
     * node to contain them: Groovy starts a chain such as {@code a.b.c} at its last part, for instance.
     */
    private static void fixPosition(Tree t) {
        if (t.isLeaf())
            return;
        List<Tree> children = new ArrayList<>(t.getChildren());
        children.sort(Comparator.comparingInt(Tree::getPos));
        t.setChildren(children);
        int start = Math.min(t.getPos(), children.get(0).getPos());
        int end = t.getEndPos();
        for (Tree c : children)
            end = Math.max(end, c.getEndPos());
        t.setPos(start);
        t.setLength(end - start);
    }

    // Declarations

    private void visitClass(ClassNode c) {
        inner(c, () -> {
            visitHeader(c, c.getAnnotations(), null, c.getNameWithoutPackage().replaceAll(".*\\$", ""));
            visitTypeParameters(c.getGenericsTypes());
            visitType(c.getUnresolvedSuperClass(false));
            for (ClassNode i : c.getUnresolvedInterfaces(false))
                visitType("Interface", i);
            visitMembers(c);
        });
    }

    private void visitMembers(ClassNode c) {
        c.getProperties().forEach(p -> visitField(p, p.getField()));
        // The fields of the properties are synthetic.
        c.getFields().stream().filter(f -> !f.isSynthetic()).forEach(f -> visitField(f, f));
        c.getDeclaredConstructors().forEach(this::visitMethod);
        c.getMethods().forEach(this::visitMethod);
        c.getObjectInitializerStatements().forEach(s -> s.visit(this));
        for (ClassNode i : module.getClasses())
            if (i.getOuterClass() == c && !(i instanceof InnerClassNode n && n.isAnonymous()))
                visitClass(i);
    }

    private void visitField(AnnotatedNode node, FieldNode f) {
        inner(node, () -> {
            visitHeader(node, f.getAnnotations(), f.getType(), f.getName());
            if (f.getInitialValueExpression() != null)
                f.getInitialValueExpression().visit(this);
        });
    }

    private void visitMethod(MethodNode m) {
        inner(m, () -> {
            String name = m instanceof ConstructorNode
                    ? m.getDeclaringClass().getNameWithoutPackage().replaceAll(".*\\$", "") : m.getName();
            visitHeader(m, m.getAnnotations(), m.getReturnType(), name);
            visitParameters(m.getParameters());
            for (ClassNode e : m.getExceptions())
                visitType(e);
            if (m.getCode() != null)
                m.getCode().visit(this);
        });
    }

    private void visitParameters(Parameter[] parameters) {
        if (parameters == null)
            return;
        for (Parameter p : parameters)
            inner(p, () -> {
                visitHeader(p, p.getAnnotations(), p.getType(), p.getName());
                if (p.hasInitialExpression())
                    p.getInitialExpression().visit(this);
            });
    }

    /**
     * Adds the annotations, modifiers, type and name that start a declaration. Groovy does not give the
     * position of the modifiers and of the name: they are searched in the source.
     */
    private void visitHeader(ASTNode node, List<AnnotationNode> annotations, ClassNode type, String name) {
        if (!hasPosition(node))
            return;
        int start = start(node);
        int end = end(node);
        for (AnnotationNode a : annotations) {
            visitAnnotation(a);
            if (hasPosition(a))
                start = Math.max(start, end(a));
        }
        int beforeName = start;
        int modifiersEnd = -1;
        if (type != null && hasPosition(type) && start(type) >= start && end(type) <= end) {
            visitType(type);
            modifiersEnd = start(type);
            beforeName = end(type);
        }
        Matcher m = Pattern.compile("(?<![\\w$])" + Pattern.quote(name) + "(?![\\w$])").matcher(text);
        m.region(beforeName, end).useTransparentBounds(true);
        if (m.find()) {
            add("Name", m.start(), m.end(), true);
            if (modifiersEnd == -1)
                modifiersEnd = m.start();
        }
        modifiers(start, modifiersEnd);
    }

    /** Adds the modifiers, including {@code def} and {@code class}, found between two offsets. */
    private void modifiers(int start, int end) {
        while (start < end && Character.isWhitespace(text.charAt(start)))
            start++;
        while (start < end && Character.isWhitespace(text.charAt(end - 1)))
            end--;
        if (start < end)
            add("Modifiers", start, end, true);
    }

    private void visitAnnotation(AnnotationNode a) {
        inner(a, () -> {
            visitType(a.getClassNode());
            a.getMembers().forEach((name, value) -> {
                if (hasPosition(value))
                    lastMatch("(?<![\\w$])" + Pattern.quote(name) + "(?=\\s*=\\s*$)", start(a), start(value), "Name");
                value.visit(this);
            });
        });
    }

    private void visitType(ClassNode c) {
        visitType("Type", c);
    }

    private void visitType(String type, ClassNode c) {
        if (c != null && hasPosition(c))
            add(type, start(c), end(c), true);
    }

    private void visitTypeParameters(GenericsType[] parameters) {
        if (parameters != null)
            for (GenericsType p : parameters)
                if (hasPosition(p))
                    add("TypeParameter", start(p), end(p), true);
    }

    // Statements and expressions that need more than their children

    @Override
    public void visitExpressionStatement(ExpressionStatement s) {
        s.getExpression().visit(this);
    }

    @Override
    public void visitForLoop(ForStatement s) {
        inner(s, () -> {
            for (Parameter p : new Parameter[] {s.getIndexVariable(), s.getValueVariable()})
                if (p != null && hasPosition(p)) {
                    // Groovy starts the variable at its name.
                    if (hasPosition(p.getType()) && end(p.getType()) <= start(p))
                        visitType(p.getType());
                    visitParameters(new Parameter[] {p});
                }
            super.visitForLoop(s);
        });
    }

    @Override
    public void visitBreakStatement(BreakStatement s) {
        leaf(s);
    }

    @Override
    public void visitContinueStatement(ContinueStatement s) {
        leaf(s);
    }

    @Override
    public void visitCatchStatement(CatchStatement s) {
        inner(s, () -> {
            // Groovy does not give the position of the caught exceptions and of their variable.
            if (hasPosition(s) && hasPosition(s.getCode())) {
                int open = text.indexOf('(', start(s));
                int close = text.lastIndexOf(')', start(s.getCode()));
                if (open != -1 && open + 1 < close)
                    add("CatchParameter", open + 1, close, true);
            }
            super.visitCatchStatement(s);
        });
    }

    @Override
    public void visitMethodCallExpression(MethodCallExpression e) {
        inner(e, () -> {
            if (!e.isImplicitThis())
                e.getObjectExpression().visit(this);
            navigation(e.getObjectExpression(), e.getMethod());
            e.getMethod().visit(this);
            e.getArguments().visit(this);
        });
    }

    @Override
    public void visitConstructorCallExpression(ConstructorCallExpression e) {
        inner(e, () -> {
            if (e.isSpecialCall()) {
                String keyword = e.isSuperCall() ? "super" : "this";
                if (hasPosition(e) && text.startsWith(keyword, start(e)))
                    add("Name", start(e), start(e) + keyword.length(), true);
            }
            else if (!e.isUsingAnonymousInnerClass())
                visitType(e.getType());
            else
                visitType(e.getType().getUnresolvedSuperClass(false));
            super.visitConstructorCallExpression(e);
            if (e.isUsingAnonymousInnerClass()) {
                int start = hasPosition(e.getArguments()) ? end(e.getArguments()) : start(e.getType());
                parents.push(add("AnonymousClassBody", start, end(e), false));
                visitMembers(e.getType());
                parents.pop();
            }
        });
    }

    @Override
    public void visitBinaryExpression(BinaryExpression e) {
        inner(e, () -> {
            super.visitBinaryExpression(e);
            operator(e.getOperation());
        });
    }

    @Override
    public void visitDeclarationExpression(DeclarationExpression e) {
        inner(e, () -> {
            Expression left = e.getLeftExpression();
            int start = hasPosition(e) ? start(e) : Integer.MAX_VALUE;
            for (AnnotationNode a : e.getAnnotations()) {
                visitAnnotation(a);
                if (hasPosition(a))
                    start = Math.max(start, end(a));
            }
            int modifiersEnd = hasPosition(left) ? start(left) : -1;
            if (left instanceof VariableExpression v && hasPosition(v.getOriginType())) {
                visitType(v.getOriginType());
                modifiersEnd = Math.min(modifiersEnd, start(v.getOriginType()));
            }
            modifiers(start, modifiersEnd);
            left.visit(this);
            // The operator is always an assignment.
            e.getRightExpression().visit(this);
        });
    }

    @Override
    public void visitPrefixExpression(PrefixExpression e) {
        inner(e, () -> {
            operator(e.getOperation());
            super.visitPrefixExpression(e);
        });
    }

    @Override
    public void visitPostfixExpression(PostfixExpression e) {
        inner(e, () -> {
            super.visitPostfixExpression(e);
            operator(e.getOperation());
        });
    }

    @Override
    public void visitCastExpression(CastExpression e) {
        inner(e, () -> {
            visitType(e.getType());
            super.visitCastExpression(e);
        });
    }

    @Override
    public void visitArrayExpression(ArrayExpression e) {
        inner(e, () -> {
            visitType(e.getElementType());
            super.visitArrayExpression(e);
            // The dimensions without a size, such as the second one of new int[1][].
            if (hasPosition(e))
                lastMatch("(\\[\\s*\\]\\s*)+$", start(e), end(e), "Dimensions");
        });
    }

    @Override
    public void visitClosureExpression(ClosureExpression e) {
        inner(e, () -> {
            visitParameters(e.getParameters());
            if (e.getCode() != null)
                visitBody(e.getCode());
        });
    }

    /** The block of a closure only repeats the closure: its statements are attached to the closure. */
    private void visitBody(Statement code) {
        if (code instanceof BlockStatement b)
            b.getStatements().forEach(s -> s.visit(this));
        else
            code.visit(this);
    }

    @Override
    public void visitConstantExpression(ConstantExpression e) {
        leaf(e);
    }

    @Override
    public void visitVariableExpression(VariableExpression e) {
        leaf(e);
    }

    @Override
    public void visitClassExpression(ClassExpression e) {
        leaf(e);
    }

    // Statements and expressions that only have children

    @Override
    public void visitBlockStatement(BlockStatement s) {
        inner(s, () -> super.visitBlockStatement(s));
    }

    @Override
    public void visitWhileLoop(WhileStatement s) {
        inner(s, () -> super.visitWhileLoop(s));
    }

    @Override
    public void visitDoWhileLoop(DoWhileStatement s) {
        inner(s, () -> super.visitDoWhileLoop(s));
    }

    @Override
    public void visitIfElse(IfStatement s) {
        inner(s, () -> super.visitIfElse(s));
    }

    @Override
    public void visitReturnStatement(ReturnStatement s) {
        inner(s, () -> super.visitReturnStatement(s));
    }

    @Override
    public void visitAssertStatement(AssertStatement s) {
        inner(s, () -> super.visitAssertStatement(s));
    }

    @Override
    public void visitTryCatchFinally(TryCatchStatement s) {
        inner(s, () -> {
            s.getResourceStatements().forEach(resource -> resource.visit(this));
            s.getTryStatement().visit(this);
            // A catch of several exceptions gives a statement for each of them, at the same position.
            int previous = -1;
            for (CatchStatement c : s.getCatchStatements()) {
                if (!hasPosition(c) || start(c) != previous)
                    c.visit(this);
                previous = hasPosition(c) ? start(c) : -1;
            }
            s.getFinallyStatement().visit(this);
        });
    }

    @Override
    public void visitSwitch(SwitchStatement s) {
        inner(s, () -> super.visitSwitch(s));
    }

    @Override
    public void visitCaseStatement(CaseStatement s) {
        inner(s, () -> super.visitCaseStatement(s));
    }

    @Override
    public void visitThrowStatement(ThrowStatement s) {
        inner(s, () -> super.visitThrowStatement(s));
    }

    @Override
    public void visitSynchronizedStatement(SynchronizedStatement s) {
        inner(s, () -> super.visitSynchronizedStatement(s));
    }

    @Override
    public void visitYieldStatement(YieldStatement s) {
        inner(s, () -> super.visitYieldStatement(s));
    }

    @Override
    public void visitStaticMethodCallExpression(StaticMethodCallExpression e) {
        inner(e, () -> super.visitStaticMethodCallExpression(e));
    }

    @Override
    public void visitTernaryExpression(TernaryExpression e) {
        inner(e, () -> super.visitTernaryExpression(e));
    }

    @Override
    public void visitShortTernaryExpression(ElvisOperatorExpression e) {
        // The condition is also the value if true.
        inner(e, () -> {
            e.getTrueExpression().visit(this);
            e.getFalseExpression().visit(this);
        });
    }

    @Override
    public void visitTupleExpression(TupleExpression e) {
        inner(e, () -> super.visitTupleExpression(e));
    }

    @Override
    public void visitMapExpression(MapExpression e) {
        List<MapEntryExpression> entries = e.getMapEntryExpressions();
        if (entries.isEmpty() || !hasPosition(e) || text.charAt(start(e)) == '[') {
            inner(e, () -> super.visitMapExpression(e));
            return;
        }
        // Groovy gives the position of all the arguments to the map of the named ones.
        MapEntryExpression first = entries.get(0);
        MapEntryExpression last = entries.get(entries.size() - 1);
        parents.push(add("NamedArguments", start(first), end(last), false));
        super.visitMapExpression(e);
        parents.pop();
    }

    @Override
    public void visitMapEntryExpression(MapEntryExpression e) {
        inner(e, () -> super.visitMapEntryExpression(e));
    }

    @Override
    public void visitListExpression(ListExpression e) {
        inner(e, () -> super.visitListExpression(e));
    }

    @Override
    public void visitRangeExpression(RangeExpression e) {
        inner(e, () -> {
            super.visitRangeExpression(e);
            between(e.getFrom(), e.getTo(), "<?\\.\\.<?");
        });
    }

    @Override
    public void visitPropertyExpression(PropertyExpression e) {
        inner(e, () -> {
            super.visitPropertyExpression(e);
            navigation(e.getObjectExpression(), e.getProperty());
        });
    }

    @Override
    public void visitAttributeExpression(AttributeExpression e) {
        inner(e, () -> {
            super.visitAttributeExpression(e);
            navigation(e.getObjectExpression(), e.getProperty());
        });
    }

    @Override
    public void visitMethodPointerExpression(MethodPointerExpression e) {
        inner(e, () -> super.visitMethodPointerExpression(e));
    }

    @Override
    public void visitMethodReferenceExpression(MethodReferenceExpression e) {
        inner(e, () -> super.visitMethodReferenceExpression(e));
    }

    @Override
    public void visitGStringExpression(GStringExpression e) {
        inner(e, () -> super.visitGStringExpression(e));
    }

    @Override
    public void visitSpreadExpression(SpreadExpression e) {
        inner(e, () -> super.visitSpreadExpression(e));
    }

    @Override
    public void visitSpreadMapExpression(SpreadMapExpression e) {
        inner(e, () -> super.visitSpreadMapExpression(e));
    }

    @Override
    public void visitNotExpression(NotExpression e) {
        inner(e, () -> super.visitNotExpression(e));
    }

    @Override
    public void visitUnaryMinusExpression(UnaryMinusExpression e) {
        inner(e, () -> super.visitUnaryMinusExpression(e));
    }

    @Override
    public void visitUnaryPlusExpression(UnaryPlusExpression e) {
        inner(e, () -> super.visitUnaryPlusExpression(e));
    }

    @Override
    public void visitBitwiseNegationExpression(BitwiseNegationExpression e) {
        inner(e, () -> super.visitBitwiseNegationExpression(e));
    }

    @Override
    public void visitArgumentlistExpression(ArgumentListExpression e) {
        inner(e, () -> super.visitArgumentlistExpression(e));
    }

    @Override
    public void visitClosureListExpression(ClosureListExpression e) {
        inner(e, () -> {
            // The parts of a for: the missing ones are marked by a semicolon.
            int position = hasPosition(e) ? start(e) : -1;
            for (Expression part : e.getExpressions()) {
                if (hasPosition(part)) {
                    part.visit(this);
                    position = end(part);
                }
                else if (position != -1) {
                    int end = text.indexOf(';', position);
                    if (end == -1 || end >= end(e))
                        break;
                    add("EmptyExpression", end, end + 1, true);
                    position = end;
                }
                position = Math.max(position, text.indexOf(';', position) + 1);
            }
        });
    }

    @Override
    public void visitSwitchExpression(SwitchExpression e) {
        inner(e, () -> super.visitSwitchExpression(e));
    }

    // Trees

    private void operator(Token t) {
        // The bracket of a subscript is already part of the index.
        if (t.getStartLine() > 0 && !t.getText().equals("[")) {
            int start = offset(t.getStartLine(), t.getStartColumn());
            if (text.startsWith(t.getText(), start))
                add("Operator", start, start + t.getText().length(), true);
        }
    }

    /** Adds the operator of a navigation, unless it is a simple dot. */
    private void navigation(Expression object, Expression member) {
        between(object, member, "\\?\\?\\.|\\?\\.|\\*\\.");
    }

    /** Adds the operator found between two expressions. */
    private void between(Expression left, Expression right, String operator) {
        if (hasPosition(left) && hasPosition(right) && end(left) < start(right))
            lastMatch(operator, end(left), start(right), "Operator");
    }

    /** Adds a leaf for the last part of the source, between two offsets, that matches an expression. */
    private void lastMatch(String regex, int start, int end, String type) {
        Matcher m = Pattern.compile(regex).matcher(text).region(start, end);
        MatchResult last = null;
        while (m.find())
            last = m.toMatchResult();
        if (last != null)
            add(type, last.start(), last.end(), true);
    }

    private void leaf(ASTNode n) {
        if (hasPosition(n))
            add(name(n), start(n), end(n), true);
    }

    /** Adds the label of a statement, which comes before its position. */
    private void visitLabel(Statement s, String label) {
        int start = text.lastIndexOf(label, start(s) - 1);
        if (start != -1 && text.substring(start + label.length(), start(s)).matches("\\s*:[\\s\\S]*"))
            add("Label", start, start + label.length(), true);
    }

    /** Adds a node and its children, or only the children when the node is not in the source. */
    private void inner(ASTNode n, Runnable children) {
        if (n == current || !hasPosition(n)) {
            children.run();
            return;
        }
        final ASTNode previous = current;
        current = n;
        parents.push(add(name(n), start(n), end(n), false));
        if (n instanceof Statement s && s.getStatementLabels() != null)
            for (String label : s.getStatementLabels())
                visitLabel(s, label);
        children.run();
        parents.pop();
        current = previous;
    }

    private Tree add(String type, int start, int end, boolean labeled) {
        Tree t = context.createTree(type(type), labeled ? text.substring(start, end) : Tree.NO_LABEL);
        t.setPos(start);
        t.setLength(end - start);
        parents.peek().addChild(t);
        return t;
    }

    private static String name(ASTNode n) {
        return n.getClass().getSimpleName();
    }

    private boolean hasPosition(ASTNode n) {
        return n.getLineNumber() > 0 && n.getLastLineNumber() > 0 && end(n) > start(n);
    }

    private int start(ASTNode n) {
        return offset(n.getLineNumber(), n.getColumnNumber());
    }

    private int end(ASTNode n) {
        return offset(n.getLastLineNumber(), n.getLastColumnNumber());
    }

    /** Groovy counts the columns in code points. */
    private int offset(int line, int column) {
        return text.offsetByCodePoints(lines.offsetFor(line, 1), column - 1);
    }
}
