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
 * Copyright 2018 Jean-Rémy Falleri <jr.falleri@gmail.com>
 */

package com.github.gumtreediff.gen.javaparser;

import com.github.gumtreediff.io.LineReader;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.Type;
import com.github.gumtreediff.tree.TypeSet;
import com.github.gumtreediff.tree.TreeContext;
import com.github.javaparser.Position;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.modules.ModuleDeclaration;
import com.github.javaparser.ast.nodeTypes.NodeWithExtends;
import com.github.javaparser.ast.nodeTypes.NodeWithImplements;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.PrimitiveType;
import com.github.javaparser.ast.type.WildcardType;
import com.github.javaparser.ast.visitor.TreeVisitor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

public class JavaParserVisitor extends TreeVisitor {

    protected TreeContext context;

    private Deque<Tree> trees;

    private LineReader reader;

    public JavaParserVisitor(LineReader reader) {
        this.context = new TreeContext();
        this.trees = new ArrayDeque<>();
        this.reader = reader;
    }

    public TreeContext getTreeContext() {
        return context;
    }

    @Override
    public void visitPreOrder(Node node) {
        process(node);
        Map<Node, NodeList<ClassOrInterfaceType>> clauses = clauses(node);
        for (Node child : new ArrayList<>(node.getChildNodes())) {
            NodeList<ClassOrInterfaceType> clause = clauses.get(child);
            if (clause == null)
                visitPreOrder(child);
            else if (clause.get(0) == child)
                visitClause(clauseType(node, clause), clause);
        }
        if (trees.size() > 0 && node.getRange().isPresent())
            trees.pop();
    }

    /**
     * Return the types listed after extends, implements and permits, with the list each one belongs to.
     * JavaParser puts them all directly under the declaration, where nothing tells them apart.
     */
    private static Map<Node, NodeList<ClassOrInterfaceType>> clauses(Node node) {
        Map<Node, NodeList<ClassOrInterfaceType>> clauses = new IdentityHashMap<>();
        if (node instanceof NodeWithExtends<?> declaration)
            declaration.getExtendedTypes().forEach(t -> clauses.put(t, declaration.getExtendedTypes()));
        if (node instanceof NodeWithImplements<?> declaration)
            declaration.getImplementedTypes().forEach(t -> clauses.put(t, declaration.getImplementedTypes()));
        if (node instanceof ClassOrInterfaceDeclaration declaration)
            declaration.getPermittedTypes().forEach(t -> clauses.put(t, declaration.getPermittedTypes()));
        return clauses;
    }

    private static String clauseType(Node node, NodeList<ClassOrInterfaceType> clause) {
        if (node instanceof NodeWithExtends<?> declaration && declaration.getExtendedTypes() == clause)
            return "ExtendedTypes";
        if (node instanceof NodeWithImplements<?> declaration && declaration.getImplementedTypes() == clause)
            return "ImplementedTypes";
        return "PermittedTypes";
    }

    private void visitClause(String type, NodeList<ClassOrInterfaceType> clause) {
        Position begin = clause.get(0).getRange().get().begin;
        Position end = clause.get(clause.size() - 1).getRange().get().end;
        push(TypeSet.type(type), "", begin, end);
        clause.forEach(this::visitPreOrder);
        trees.pop();
    }

    @Override
    public void process(Node node) {
        pushNode(node, label(node));
    }

    /**
     * Return what distinguishes the node from the others of the same type, and that its children do not show.
     */
    private static String label(Node node) {
        return switch (node) {
            case Name n -> n.getIdentifier(); //FIXME: might be better to flatten name hierarchies.
            case SimpleName n -> n.getIdentifier();
            case StringLiteralExpr n -> n.asString();
            case BooleanLiteralExpr n -> Boolean.toString(n.getValue());
            case LiteralStringValueExpr n -> n.getValue();
            case PrimitiveType n -> n.asString();
            case Modifier n -> n.getKeyword().asString();
            case BinaryExpr n -> n.getOperator().asString();
            case AssignExpr n -> n.getOperator().asString();
            // Tells i++ from ++i.
            case UnaryExpr n -> (n.getOperator().isPostfix() ? "_" : "") + n.getOperator().asString();
            case MethodReferenceExpr n -> n.getIdentifier();
            case ImportDeclaration n -> (n.isStatic() ? "static" : "") + (n.isAsterisk() ? "*" : "");
            case ModuleDeclaration n -> n.isOpen() ? "open" : "";
            case ClassOrInterfaceDeclaration n -> n.isInterface() ? "interface" : "class";
            case InitializerDeclaration n -> n.isStatic() ? "static" : "";
            case Parameter n -> n.isVarArgs() ? "..." : "";
            case WildcardType n -> n.getExtendedType().isPresent() ? "extends"
                    : n.getSuperType().isPresent() ? "super" : "";
            case ExplicitConstructorInvocationStmt n -> n.isThis() ? "this" : "super";
            case SwitchEntry n -> (n.isDefault() ? "default" : "case")
                    + (n.getType() == SwitchEntry.Type.STATEMENT_GROUP ? ":" : "->");
            default -> "";
        };
    }

    protected void pushNode(Node n, String label) {
        n.getRange().ifPresent(range -> push(nodeAsSymbol(n), label, range.begin, range.end));
    }

    protected Type nodeAsSymbol(Node n) {
        return TypeSet.type(n.getClass().getSimpleName());
    }

    private void push(Type type, String label, Position begin, Position end) {
        int startPos = reader.offsetFor(begin.line, begin.column);
        Tree t = context.createTree(type, label);
        t.setPos(startPos);
        t.setLength(reader.offsetFor(end.line, end.column + 1) - startPos);

        if (trees.isEmpty())
            context.setRoot(t);
        else {
            Tree parent = trees.peek();
            t.setParentAndUpdateChildren(parent);
        }

        trees.push(t);
    }
}
